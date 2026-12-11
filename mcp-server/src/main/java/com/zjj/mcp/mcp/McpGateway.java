package com.zjj.mcp.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zjj.mcp.token.entity.McpUserTokenEntity;
import io.modelcontextprotocol.spec.McpSchema;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerStreamableHttpProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.RouterFunctions;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.servlet.function.ServerResponse;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * MCP 薄 adapter：接管 {@code /mcp} 的 GET/POST/DELETE 路由。
 *
 * <p>背景：Spring AI 1.1.0 的服务端没有「按身份过滤 {@code tools/list}」的原生扩展点（见 spike 结论），
 * 所以这里自研接管路由：GET/DELETE 原样委托 SDK，POST 读一次 body 后判断方法，
 * 列表类请求按 Token 过滤后直接返回 {@code application/json}，其余（initialize/notifications/tools 调用）原样委托 SDK。</p>
 *
 * @author zhoucx 2026/12/05
 */
@Component
public class McpGateway {

    private static final Logger logger = LoggerFactory.getLogger(McpGateway.class);

    /** 拦截并自研过滤的 JSON-RPC 列表方法 */
    private static final Set<String> INTERCEPTED_LIST_METHODS = Set.of(McpSchema.METHOD_TOOLS_LIST,
            McpSchema.METHOD_PROMPT_LIST, McpSchema.METHOD_RESOURCES_LIST, McpSchema.METHOD_RESOURCES_TEMPLATES_LIST);

    /** 鉴权失败的错误码（MCP 自定义区间） */
    private static final int UNAUTHORIZED_CODE = -32001;

    /** Bearer 前缀 */
    private static final String BEARER_PREFIX = "Bearer ";

    /** MCP 会话头（HTTP 头大小写不敏感） */
    private static final String SESSION_ID_HEADER = "mcp-session-id";

    @Autowired
    @Qualifier("mcpServerObjectMapper")
    private ObjectMapper objectMapper;

    @Autowired
    private McpServerStreamableHttpProperties streamableHttpProperties;

    @Autowired
    private McpCapabilityListService capabilityListService;

    @Autowired
    private McpTokenValidator tokenValidator;

    /**
     * 用自研路由包一层 SDK 路由。
     *
     * @param sdkRouter SDK transport 自带的路由函数
     * @return 接管后的路由函数
     */
    public RouterFunction<ServerResponse> routerFunction(RouterFunction<ServerResponse> sdkRouter) {
        String endpoint = streamableHttpProperties.getMcpEndpoint();
        return RouterFunctions.route()
                // GET（SSE 通道）与 DELETE（关会话）不需要读 body，原样委托。
                .GET(endpoint, request -> delegate(sdkRouter, request))
                .DELETE(endpoint, request -> delegate(sdkRouter, request))
                // POST 需要先看方法名，判断是否要自研过滤。
                .POST(endpoint, request -> handlePost(sdkRouter, request))
                .build();
    }

    /**
     * 把请求原样交给 SDK 的路由处理。
     *
     * @param sdkRouter SDK 路由函数
     * @param request   请求
     * @return 响应
     */
    private ServerResponse delegate(RouterFunction<ServerResponse> sdkRouter, ServerRequest request) throws Exception {
        return sdkRouter.route(request)
                .orElseThrow(() -> new IllegalStateException("MCP 路由未命中：" + request.uri()))
                .handle(request);
    }

    /**
     * 处理 POST：body 只能读一次，读出后构造副本，按方法名决定自研过滤还是委托。
     *
     * @param sdkRouter SDK 路由函数
     * @param request   请求
     * @return 响应
     */
    private ServerResponse handlePost(RouterFunction<ServerResponse> sdkRouter, ServerRequest request) throws Exception {
        // 1、读一次 body，用于判定方法；随后构造副本继续后续处理。
        String body;
        try {
            body = request.body(String.class);
        } catch (Exception e) {
            // body 读取失败就直接交给 SDK，让协议层按它自己的规则报错。
            return delegate(sdkRouter, request);
        }
        ServerRequest requestCopy = ServerRequest.from(request).body(body).build();

        // 2、解析 JSON-RPC 方法名。
        JsonNode json = tryReadTree(body);
        String method = json == null ? "" : json.path("method").asText();

        // 3、列表类请求：自研按 Token 过滤后返回 JSON。
        if (INTERCEPTED_LIST_METHODS.contains(method)) {
            return handleList(requestCopy, json, method);
        }

        // 4、其余请求（initialize/notifications/tools/call 等）原样委托 SDK。
        return delegate(sdkRouter, requestCopy);
    }

    /**
     * 自研处理列表类方法（tools/list、prompts/list、resources/list）：先校验会话头与 Token，
     * 再按 Token 过滤后直接返回 {@code application/json}。
     *
     * @param request 请求（副本）
     * @param json    已解析的 JSON-RPC 请求体
     * @param method  JSON-RPC 方法名
     * @return 响应
     */
    private ServerResponse handleList(ServerRequest request, JsonNode json, String method) {
        Object id = json.get("id") == null ? null : objectMapper.convertValue(json.get("id"), Object.class);

        // 1、按协议要求 mcp-session-id 头存在（但不校验会话是否真实存在）。
        // shortcut: 不查会话是否存在（列表内容仅取决于 Token，无越权风险），若需严格协议语义再引入 Redis 会话表。
        if (request.headers().firstHeader(SESSION_ID_HEADER) == null) {
            return jsonResponse(jsonRpcError(id, McpSchema.ErrorCodes.INVALID_REQUEST, "Missing mcp-session-id header"));
        }

        // 2、校验 Token。
        String rawToken = extractBearer(request.headers().firstHeader(HttpHeaders.AUTHORIZATION));
        McpUserTokenEntity token = tokenValidator.resolve(rawToken);
        if (token == null) {
            return jsonResponse(jsonRpcError(id, UNAUTHORIZED_CODE, "Unauthorized: invalid or expired token"));
        }

        // 3、按方法名过滤出对应类型的可见能力并返回。
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        if (McpSchema.METHOD_PROMPT_LIST.equals(method)) {
            result.put("prompts", capabilityListService.visiblePrompts(token));
        } else if (McpSchema.METHOD_RESOURCES_LIST.equals(method)) {
            result.put("resources", capabilityListService.visibleResources(token));
        } else if (McpSchema.METHOD_RESOURCES_TEMPLATES_LIST.equals(method)) {
            // 能力模型不支持 URI 模板，恒返回空（仍走鉴权，保持与前两类一致的失败语义）。
            result.put("resourceTemplates", List.of());
        } else {
            result.put("tools", capabilityListService.visibleTools(token));
        }
        return jsonResponse(jsonRpcResult(id, result));
    }

    /**
     * 构造 JSON-RPC 成功响应。
     *
     * @param id     JSON-RPC 请求 id
     * @param result 结果体
     * @return 响应对象
     */
    private Map<String, Object> jsonRpcResult(Object id, Object result) {
        Map<String, Object> response = new LinkedHashMap<String, Object>();
        response.put("jsonrpc", McpSchema.JSONRPC_VERSION);
        response.put("id", id);
        response.put("result", result);
        return response;
    }

    /**
     * 构造 JSON-RPC 错误响应。
     *
     * @param id      JSON-RPC 请求 id
     * @param code    错误码
     * @param message 错误信息
     * @return 响应对象
     */
    private Map<String, Object> jsonRpcError(Object id, int code, String message) {
        Map<String, Object> error = new LinkedHashMap<String, Object>();
        error.put("code", code);
        error.put("message", message);

        Map<String, Object> response = new LinkedHashMap<String, Object>();
        response.put("jsonrpc", McpSchema.JSONRPC_VERSION);
        response.put("id", id);
        response.put("error", error);
        return response;
    }

    /**
     * 把响应体序列化为 {@code application/json} 返回（HTTP 状态码恒为 200，真实状态在 JSON-RPC 里）。
     *
     * @param payload 响应对象
     * @return 响应
     */
    private ServerResponse jsonResponse(Object payload) {
        try {
            // 显式带 charset=UTF-8：能力说明、Prompt 模板等含中文时客户端才能正确解码。
            return ServerResponse.ok()
                    .contentType(new MediaType(MediaType.APPLICATION_JSON, StandardCharsets.UTF_8))
                    .body(objectMapper.writeValueAsString(payload));
        } catch (Exception e) {
            logger.error("MCP 响应序列化失败", e);
            throw new IllegalStateException("MCP 响应序列化失败", e);
        }
    }

    /**
     * 安全地解析 JSON，失败返回 null。
     *
     * @param body 请求体
     * @return 解析结果，失败时返回 null
     */
    private JsonNode tryReadTree(String body) {
        try {
            return objectMapper.readTree(body);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 从 Authorization 头里取出 Bearer Token；只认 Bearer，忽略 query 参数。
     *
     * @param authorization Authorization 头原值，可为 null
     * @return Token 明文，非 Bearer 或缺失时返回 null
     */
    public static String extractBearer(String authorization) {
        if (authorization == null) {
            return null;
        }
        String trimmed = authorization.trim();
        if (trimmed.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
            String token = trimmed.substring(BEARER_PREFIX.length()).trim();
            return token.isEmpty() ? null : token;
        }
        return null;
    }
}
