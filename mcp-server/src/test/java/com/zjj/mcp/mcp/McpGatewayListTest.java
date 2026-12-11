package com.zjj.mcp.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zjj.mcp.token.entity.McpUserTokenEntity;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerStreamableHttpProperties;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.servlet.function.ServerResponse;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * {@link McpGateway} 列表请求鉴权路径测试。
 *
 * <p>覆盖清单 P3-4：无会话头被拒、Token 无效被拒、Token 有效时返回按身份过滤的列表。
 * 不起 Spring 上下文（无需 MySQL/Redis），直接驱动功能式路由；调用级鉴权不在本类边界内。</p>
 *
 * @author zhoucx 2026/12/09
 */
class McpGatewayListTest {

    /** 与 McpGateway 内部保持一致的鉴权失败错误码 */
    private static final int UNAUTHORIZED_CODE = -32001;

    private McpGateway gateway;

    private McpCapabilityListService capabilityListService;

    private McpTokenValidator tokenValidator;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 组装被测网关，外部依赖用 Mock，路由端点固定为 /mcp。
     */
    @BeforeEach
    void setUp() {
        capabilityListService = mock(McpCapabilityListService.class);
        tokenValidator = mock(McpTokenValidator.class);

        McpServerStreamableHttpProperties properties = mock(McpServerStreamableHttpProperties.class);
        when(properties.getMcpEndpoint()).thenReturn("/mcp");

        gateway = new McpGateway();
        ReflectionTestUtils.setField(gateway, "objectMapper", objectMapper);
        ReflectionTestUtils.setField(gateway, "streamableHttpProperties", properties);
        ReflectionTestUtils.setField(gateway, "capabilityListService", capabilityListService);
        ReflectionTestUtils.setField(gateway, "tokenValidator", tokenValidator);
    }

    /**
     * 缺 mcp-session-id 头：按协议报 INVALID_REQUEST。
     */
    @Test
    void missingSessionHeaderRejected() throws Exception {
        JsonNode body = invokeToolsList(null, "Bearer whatever");
        assertEquals(McpSchema.ErrorCodes.INVALID_REQUEST, body.path("error").path("code").asInt());
    }

    /**
     * Token 无效（resolve 返回 null）：返回鉴权失败错误码。
     */
    @Test
    void invalidTokenRejected() throws Exception {
        when(tokenValidator.resolve("bad")).thenReturn(null);

        JsonNode body = invokeToolsList("s1", "Bearer bad");
        assertEquals(UNAUTHORIZED_CODE, body.path("error").path("code").asInt());
    }

    /**
     * Token 有效：返回该身份可见的工具列表（此处验证过滤结果的透传）。
     */
    @Test
    void visibleTokenReturnsFilteredTools() throws Exception {
        McpUserTokenEntity token = new McpUserTokenEntity();
        when(tokenValidator.resolve("good")).thenReturn(token);
        McpSchema.Tool tool = McpSchema.Tool.builder()
                .name("biz_query")
                .description("查询订单")
                .inputSchema(new McpSchema.JsonSchema("object", Map.of(), List.of(), null, null, null))
                .build();
        when(capabilityListService.visibleTools(token)).thenReturn(List.of(tool));

        JsonNode body = invokeToolsList("s1", "Bearer good");
        assertEquals(1, body.path("result").path("tools").size());
        assertEquals("biz_query", body.path("result").path("tools").get(0).path("name").asText());
    }

    /**
     * 走一遍 tools/list 请求，把响应体解析成 JSON 返回。
     *
     * @param sessionId      mcp-session-id 头，为 null 表示不带
     * @param authorization  Authorization 头，为 null 表示不带
     * @return 响应 JSON
     */
    private JsonNode invokeToolsList(String sessionId, String authorization) throws Exception {
        MockHttpServletRequest servletRequest = new MockHttpServletRequest("POST", "/mcp");
        servletRequest.setContentType(MediaType.APPLICATION_JSON_VALUE);
        servletRequest.setContent("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}"
                .getBytes(StandardCharsets.UTF_8));
        if (sessionId != null) {
            servletRequest.addHeader("mcp-session-id", sessionId);
        }
        if (authorization != null) {
            servletRequest.addHeader(HttpHeaders.AUTHORIZATION, authorization);
        }

        List<HttpMessageConverter<?>> converters = List.of(new StringHttpMessageConverter());
        ServerRequest request = ServerRequest.create(servletRequest, converters);

        // 列表请求不会委托 SDK，sdkRouter 给个空实现即可。
        RouterFunction<ServerResponse> sdkRouter = r -> Optional.empty();
        ServerResponse response = gateway.routerFunction(sdkRouter).route(request).get().handle(request);

        MockHttpServletResponse servletResponse = new MockHttpServletResponse();
        response.writeTo(servletRequest, servletResponse, new ServerResponse.Context() {
            @Override
            public List<HttpMessageConverter<?>> messageConverters() {
                return converters;
            }
        });
        return objectMapper.readTree(servletResponse.getContentAsString());
    }
}
