package com.zjj.mcp.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zjj.mcp.capability.constant.CapabilityConstant;
import com.zjj.mcp.capability.entity.McpCapabilityEntity;
import com.zjj.mcp.capability.mapper.McpCapabilityMapper;
import com.zjj.mcp.capability.service.CapabilityVisibilityService;
import com.zjj.mcp.token.entity.McpUserTokenEntity;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * {@link McpCapabilityListService} 单元测试：坏定义的能力只跳过，不拖垮整个列表。
 *
 * @author zhoucx 2026/12/09
 */
class McpCapabilityListServiceTest {

    private McpCapabilityListService service;

    private McpCapabilityMapper capabilityMapper;

    private CapabilityVisibilityService visibilityService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 组装被测服务，映射与可见性用 Mock，ObjectMapper 用真实实现。
     */
    @BeforeEach
    void setUp() {
        capabilityMapper = mock(McpCapabilityMapper.class);
        visibilityService = mock(CapabilityVisibilityService.class);

        service = new McpCapabilityListService();
        ReflectionTestUtils.setField(service, "capabilityMapper", capabilityMapper);
        ReflectionTestUtils.setField(service, "visibilityService", visibilityService);
        ReflectionTestUtils.setField(service, "objectMapper", objectMapper);
    }

    /**
     * 一条定义坏、一条正常：坏能力被跳过，正常能力照常下发。
     */
    @Test
    void skipsBadDefinitionAndKeepsGoodOnes() {
        McpCapabilityEntity good = new McpCapabilityEntity();
        good.setCapabilityType(CapabilityConstant.TYPE_TOOL);
        good.setCapabilityCode("good_tool");
        good.setDescription("ok");
        good.setDefinition("{\"inputSchema\":{\"type\":\"object\"}}");

        McpCapabilityEntity bad = new McpCapabilityEntity();
        bad.setCapabilityType(CapabilityConstant.TYPE_TOOL);
        bad.setCapabilityCode("bad_tool");
        bad.setDefinition("this is not json");

        when(visibilityService.visibleCodes(eq(CapabilityConstant.TYPE_TOOL), any()))
                .thenReturn(Set.of("good_tool", "bad_tool"));
        when(capabilityMapper.selectPublishedByType(CapabilityConstant.TYPE_TOOL))
                .thenReturn(List.of(good, bad));

        List<McpSchema.Tool> tools = service.visibleTools(new McpUserTokenEntity());

        assertEquals(1, tools.size());
        assertEquals("good_tool", tools.get(0).name());
    }
}
