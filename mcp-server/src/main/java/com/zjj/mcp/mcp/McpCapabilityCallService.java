package com.zjj.mcp.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zjj.mcp.audit.constant.AuditConstant;
import com.zjj.mcp.audit.entity.McpAuditLogEntity;
import com.zjj.mcp.audit.service.AuditService;
import com.zjj.mcp.builtin.BuiltinToolRegistry;
import com.zjj.mcp.capability.constant.CapabilityConstant;
import com.zjj.mcp.capability.entity.McpCapabilityEntity;
import com.zjj.mcp.capability.mapper.McpCapabilityMapper;
import com.zjj.mcp.capability.service.CapabilityVisibilityService;
import com.zjj.mcp.common.apires.CommonErrorCode;
import com.zjj.mcp.common.exception.BusinessException;
import com.zjj.mcp.ratelimit.RateLimitService;
import com.zjj.mcp.runtime.CapabilityDslEngine;
import com.zjj.mcp.runtime.PromptRenderer;
import com.zjj.mcp.storage.StorageService;
import com.zjj.mcp.token.entity.McpUserTokenEntity;
import io.modelcontextprotocol.spec.McpError;
import io.modelcontextprotocol.spec.McpSchema;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * MCP 能力调用服务：{@code tools/call}、{@code prompts/get}、{@code resources/read} 三类请求的执行入口。
 *
 * <p>所有调用都先经过这里鉴权（纵深防御）：解析 Token → 求可见集 → 校验 → 执行。
 * 即使客户端知道某个能力名，只要该 Token 不可见就拒绝，与各 list 方法的过滤相互独立。</p>
 *
 * @author zhoucx 2026/12/05
 */
@Component
public class McpCapabilityCallService {

    private static final Logger logger = LoggerFactory.getLogger(McpCapabilityCallService.class);

    /** 资源定义里内联文本的字段名 */
    private static final String FIELD_CONTENT_TEXT = "contentText";

    /** 资源/技能定义里对象键的字段名 */
    private static final String FIELD_OBJECT_KEY = "objectKey";

    private static final String DEFAULT_MIME_TYPE = "application/octet-stream";

    /** 鉴权失败错误码（MCP 自定义区间），与 McpGateway 列表拦截保持一致 */
    private static final int UNAUTHORIZED_CODE = -32001;

    /** 无权限错误码（MCP 自定义区间） */
    private static final int FORBIDDEN_CODE = -32003;

    /** 审计文本的最大长度，避免写入超长内容 */
    private static final int MAX_AUDIT_TEXT_LENGTH = 1000;

    @Autowired
    private McpTokenValidator tokenValidator;

    @Autowired
    private CapabilityVisibilityService visibilityService;

    @Autowired
    private BuiltinToolRegistry builtinToolRegistry;

    @Autowired
    private CapabilityDslEngine capabilityDslEngine;

    @Autowired
    private McpCapabilityMapper capabilityMapper;

    @Autowired
    private PromptRenderer promptRenderer;

    @Autowired
    private StorageService storageService;

    @Autowired
    private AuditService auditService;

    @Autowired
    private RateLimitService rateLimitService;

    @Autowired
    @Qualifier("mcpServerObjectMapper")
    private ObjectMapper objectMapper;

    /**
     * 鉴权并执行一次工具调用。
     *
     * @param capabilityCode 工具编码（即 MCP 工具名）
     * @param rawToken       请求头带来的 Token 明文
     * @param arguments      工具入参，可为 null
     * @return 工具调用结果；鉴权失败或执行异常时返回 isError=true 的结果
     */
    public McpSchema.CallToolResult call(String capabilityCode, String rawToken, Map<String, Object> arguments) {
        long startTime = System.currentTimeMillis();
        Map<String, Object> args = arguments == null ? new HashMap<String, Object>() : arguments;

        // 1、校验 Token。
        McpUserTokenEntity token = tokenValidator.resolve(rawToken);
        if (token == null) {
            logger.warn("MCP 工具调用被拒绝：Token 无效，tool={}", capabilityCode);
            recordAudit(null, null, CapabilityConstant.TYPE_TOOL, capabilityCode, args, AuditConstant.STATUS_DENIED,
                    System.currentTimeMillis() - startTime, "UNAUTHORIZED", "invalid or expired token");
            return errorResult("Unauthorized: invalid or expired token");
        }

        // 2、校验该 Token 对目标工具的可见性（调用侧鉴权，独立于列表过滤）。
        if (!visibilityService.isVisible(CapabilityConstant.TYPE_TOOL, capabilityCode, token)) {
            logger.warn("MCP 工具调用被拒绝：无权限，tool={}，tokenId={}", capabilityCode, token.getId());
            recordAudit(token, null, CapabilityConstant.TYPE_TOOL, capabilityCode, args, AuditConstant.STATUS_DENIED,
                    System.currentTimeMillis() - startTime, "FORBIDDEN", "capability not granted to this token");
            return errorResult("Forbidden: capability not granted to this token");
        }

        // 3、限流：按能力的每分钟上限判断是否放行（多实例共用 Redis 计数）。
        McpCapabilityEntity capability = capabilityMapper.selectByTypeAndCode(CapabilityConstant.TYPE_TOOL,
                capabilityCode);
        if (capability != null && !rateLimitService.tryAcquire(capabilityCode, token.getId(),
                capability.getRateLimitPerMinute())) {
            logger.warn("MCP 工具调用被限流：tool={}，tokenId={}", capabilityCode, token.getId());
            recordAudit(token, capability, CapabilityConstant.TYPE_TOOL, capabilityCode, args,
                    AuditConstant.STATUS_DENIED, System.currentTimeMillis() - startTime, "RATE_LIMITED",
                    "rate limit exceeded");
            return errorResult("Rate limit exceeded, please retry later");
        }

        // 4、执行并记录审计。
        try {
            String text = executeTool(capabilityCode, capability, args);
            recordAudit(token, capability, CapabilityConstant.TYPE_TOOL, capabilityCode, args,
                    AuditConstant.STATUS_SUCCESS, System.currentTimeMillis() - startTime, null, null);
            return McpSchema.CallToolResult.builder().addTextContent(text).build();
        } catch (BusinessException e) {
            logger.warn("MCP 工具执行失败：tool={}，原因={}", capabilityCode, e.getMessage());
            recordAudit(token, capability, CapabilityConstant.TYPE_TOOL, capabilityCode, args,
                    AuditConstant.STATUS_FAILED, System.currentTimeMillis() - startTime, String.valueOf(e.getCode()),
                    e.getMessage());
            return errorResult(e.getMessage());
        } catch (Exception e) {
            logger.error("MCP 工具执行异常：tool=" + capabilityCode, e);
            recordAudit(token, capability, CapabilityConstant.TYPE_TOOL, capabilityCode, args,
                    AuditConstant.STATUS_FAILED, System.currentTimeMillis() - startTime, "SYSTEM_ERROR",
                    e.getMessage());
            return errorResult("工具执行失败：" + e.getMessage());
        }
    }

    /**
     * 执行工具并返回可下发的文本结果：内置工具走注册中心，动态工具走 DSL 引擎。
     *
     * @param capabilityCode 工具编码
     * @param capability     能力实体，可为 null（为空时按编码回查）
     * @param args           工具入参
     * @return 结果 JSON 文本
     * @throws Exception 结果序列化异常
     */
    private String executeTool(String capabilityCode, McpCapabilityEntity capability, Map<String, Object> args)
            throws Exception {
        // 1、内置工具直接交给注册中心执行。
        if (builtinToolRegistry.get(capabilityCode) != null) {
            Object result = builtinToolRegistry.execute(capabilityCode, args);
            return result == null ? "null" : objectMapper.writeValueAsString(result);
        }

        // 2、动态工具取定义里的 dsl 交给 DSL 引擎执行。
        McpCapabilityEntity entity = capability == null
                ? requireCapability(CapabilityConstant.TYPE_TOOL, capabilityCode) : capability;
        JsonNode dsl = readDefinition(entity).path("dsl");
        if (!dsl.isObject()) {
            throw new BusinessException(CommonErrorCode.SYSTEM_ERROR.getCode(), "工具定义缺少可执行的 dsl：" + capabilityCode);
        }
        return capabilityDslEngine.execute(dsl.toString(), args);
    }

    /**
     * 记录一次能力调用审计（写入失败只告警，不影响调用结果）。
     *
     * @param token          调用方 Token，未通过校验时可为 null
     * @param capability     能力实体，可为 null
     * @param capabilityType 能力类型：TOOL/PROMPT/RESOURCE/SKILL
     * @param capabilityCode 能力编码
     * @param args           请求参数
     * @param status         结果：SUCCESS/FAILED/DENIED
     * @param durationMs     耗时（毫秒）
     * @param errorCode      失败错误码，成功时为 null
     * @param errorMessage   失败原因，成功时为 null
     */
    private void recordAudit(McpUserTokenEntity token, McpCapabilityEntity capability, String capabilityType,
                             String capabilityCode, Map<String, Object> args, String status, long durationMs,
                             String errorCode, String errorMessage) {
        McpAuditLogEntity audit = new McpAuditLogEntity();
        audit.setPhase(AuditConstant.PHASE_MCP);
        audit.setAction(AuditConstant.ACTION_CALL);
        audit.setCapabilityType(capabilityType);
        audit.setCapabilityCode(capabilityCode);
        audit.setCapabilityName(capability == null ? null : capability.getName());
        audit.setRequestParams(summarize(safeJson(args)));
        audit.setStatus(status);
        audit.setDurationMs(durationMs);
        audit.setErrorCode(errorCode);
        audit.setErrorMessage(errorMessage);
        if (token != null) {
            audit.setTokenId(token.getId());
            audit.setTokenPrefix(token.getTokenPrefix());
            audit.setUserId(token.getUserId());
        }
        auditService.record(audit);
    }

    /**
     * 序列化参数，失败返回 null（审计不能因参数序列化失败而中断）。
     *
     * @param value 待序列化对象
     * @return JSON 文本，失败时返回 null
     */
    private String safeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 截断审计文本，避免写入超长内容。
     *
     * @param value 原文本
     * @return 截断后的文本
     */
    private String summarize(String value) {
        if (value == null || value.length() <= MAX_AUDIT_TEXT_LENGTH) {
            return value;
        }
        return value.substring(0, MAX_AUDIT_TEXT_LENGTH);
    }

    /**
     * 鉴权并渲染一次 Prompt 获取请求。
     *
     * @param capabilityCode Prompt 编码（即 MCP Prompt 名）
     * @param rawToken       请求头带来的 Token 明文
     * @param arguments      模板参数，可为 null
     * @return Prompt 结果；鉴权或参数不合法时抛业务异常（SDK 会转成 JSON-RPC error）
     */
    public McpSchema.GetPromptResult getPrompt(String capabilityCode, String rawToken, Map<String, Object> arguments) {
        long startTime = System.currentTimeMillis();
        Map<String, Object> args = arguments == null ? new HashMap<String, Object>() : arguments;

        // 1、校验 Token 与可见性（失败时已在 requireVisibleToken 内记录审计）。
        McpUserTokenEntity token = requireVisibleToken(CapabilityConstant.TYPE_PROMPT, capabilityCode, rawToken, args);

        // 2、取 Prompt 定义并渲染模板。
        McpCapabilityEntity entity = requireCapability(CapabilityConstant.TYPE_PROMPT, capabilityCode);
        try {
            String template = readDefinition(entity).path("template").asText();
            String text = promptRenderer.render(template, arguments);

            // 3、包装成一条 user 消息返回。
            McpSchema.PromptMessage message = new McpSchema.PromptMessage(McpSchema.Role.USER,
                    new McpSchema.TextContent(text));
            logger.info("MCP Prompt 获取成功：prompt={}，tokenId={}", capabilityCode, token.getId());
            recordAudit(token, entity, CapabilityConstant.TYPE_PROMPT, capabilityCode, args,
                    AuditConstant.STATUS_SUCCESS, System.currentTimeMillis() - startTime, null, null);
            return new McpSchema.GetPromptResult(entity.getDescription(), Collections.singletonList(message));
        } catch (BusinessException e) {
            recordAudit(token, entity, CapabilityConstant.TYPE_PROMPT, capabilityCode, args,
                    AuditConstant.STATUS_FAILED, System.currentTimeMillis() - startTime, String.valueOf(e.getCode()),
                    e.getMessage());
            throw e;
        } catch (RuntimeException e) {
            recordAudit(token, entity, CapabilityConstant.TYPE_PROMPT, capabilityCode, args,
                    AuditConstant.STATUS_FAILED, System.currentTimeMillis() - startTime, "SYSTEM_ERROR",
                    e.getMessage());
            throw e;
        }
    }

    /**
     * 鉴权并读取一次资源请求。
     *
     * <p>内联文本资源直接返回文本；文件型资源（{@code objectKey}）下发短时效预签名 URL，
     * 不把 objectKey 暴露给客户端。</p>
     *
     * @param capabilityType 能力类型：RESOURCE 或 SKILL
     * @param capabilityCode 能力编码
     * @param rawToken       请求头带来的 Token 明文
     * @return 资源读取结果；鉴权失败或定义不完整时抛业务异常
     */
    public McpSchema.ReadResourceResult readResource(String capabilityType, String capabilityCode, String rawToken) {
        long startTime = System.currentTimeMillis();
        Map<String, Object> args = new HashMap<String, Object>();

        // 1、校验 Token 与可见性（失败时已在 requireVisibleToken 内记录审计）。
        McpUserTokenEntity token = requireVisibleToken(capabilityType, capabilityCode, rawToken, args);

        // 2、取能力定义，决定下发文本还是预签名 URL。
        McpCapabilityEntity entity = requireCapability(capabilityType, capabilityCode);
        try {
            JsonNode definition = readDefinition(entity);
            String text = resolveResourceText(definition);

            // 3、返回资源内容。
            String mimeType = definition.path("mimeType").asText();
            String uri = McpCapabilityListService.resourceUri(capabilityType, capabilityCode);
            List<McpSchema.ResourceContents> contents = Collections.<McpSchema.ResourceContents>singletonList(
                    new McpSchema.TextResourceContents(uri, mimeType.isEmpty() ? DEFAULT_MIME_TYPE : mimeType, text));
            logger.info("MCP 资源读取成功：type={}，code={}，tokenId={}", capabilityType, capabilityCode, token.getId());
            recordAudit(token, entity, capabilityType, capabilityCode, args, AuditConstant.STATUS_SUCCESS,
                    System.currentTimeMillis() - startTime, null, null);
            return new McpSchema.ReadResourceResult(contents);
        } catch (BusinessException e) {
            recordAudit(token, entity, capabilityType, capabilityCode, args, AuditConstant.STATUS_FAILED,
                    System.currentTimeMillis() - startTime, String.valueOf(e.getCode()), e.getMessage());
            throw e;
        } catch (RuntimeException e) {
            recordAudit(token, entity, capabilityType, capabilityCode, args, AuditConstant.STATUS_FAILED,
                    System.currentTimeMillis() - startTime, "SYSTEM_ERROR", e.getMessage());
            throw e;
        }
    }

    /**
     * 解析资源定义对应的下发内容。
     *
     * @param definition 能力定义根节点
     * @return 内联文本或预签名 URL
     */
    private String resolveResourceText(JsonNode definition) {
        // 1、内联文本资源直接返回文本。
        if (definition.hasNonNull(FIELD_CONTENT_TEXT)) {
            return definition.path(FIELD_CONTENT_TEXT).asText();
        }

        // 2、文件型资源下发短时效预签名 URL。
        if (definition.hasNonNull(FIELD_OBJECT_KEY)) {
            return storageService.presignGetUrl(definition.path(FIELD_OBJECT_KEY).asText());
        }

        // 3、两者都没有属于定义不完整。
        throw new BusinessException(CommonErrorCode.SYSTEM_ERROR.getCode(), "资源定义缺少 contentText 或 objectKey");
    }

    /**
     * 解析 Token 并校验可见性，失败抛业务异常并记录一条 DENIED 审计。
     *
     * @param capabilityType 能力类型
     * @param capabilityCode 能力编码
     * @param rawToken       Token 明文
     * @param args           请求参数，用于审计留痕
     * @return 有效 Token 实体
     */
    private McpUserTokenEntity requireVisibleToken(String capabilityType, String capabilityCode, String rawToken,
                                                   Map<String, Object> args) {
        long startTime = System.currentTimeMillis();
        McpUserTokenEntity token = tokenValidator.resolve(rawToken);
        if (token == null) {
            logger.warn("MCP 能力调用被拒绝：Token 无效，type={}，code={}", capabilityType, capabilityCode);
            recordAudit(null, null, capabilityType, capabilityCode, args, AuditConstant.STATUS_DENIED,
                    System.currentTimeMillis() - startTime, "UNAUTHORIZED", "invalid or expired token");
            // 用 McpError 抛出，SDK 才会把这里的错误码原样透给客户端（否则会被包成 -32603）。
            throw McpError.builder(UNAUTHORIZED_CODE).message("Unauthorized: invalid or expired token").build();
        }
        if (!visibilityService.isVisible(capabilityType, capabilityCode, token)) {
            logger.warn("MCP 能力调用被拒绝：无权限，type={}，code={}，tokenId={}", capabilityType, capabilityCode, token.getId());
            recordAudit(token, null, capabilityType, capabilityCode, args, AuditConstant.STATUS_DENIED,
                    System.currentTimeMillis() - startTime, "FORBIDDEN", "capability not granted to this token");
            throw McpError.builder(FORBIDDEN_CODE).message("Forbidden: capability not granted to this token").build();
        }
        return token;
    }

    /**
     * 按类型与编码取能力，不存在时抛业务异常。
     *
     * @param capabilityType 能力类型
     * @param capabilityCode 能力编码
     * @return 能力实体
     */
    private McpCapabilityEntity requireCapability(String capabilityType, String capabilityCode) {
        McpCapabilityEntity entity = capabilityMapper.selectByTypeAndCode(capabilityType, capabilityCode);
        if (entity == null) {
            throw new BusinessException(CommonErrorCode.NOT_FOUND.getCode(), "能力不存在：" + capabilityCode);
        }
        return entity;
    }

    /**
     * 解析能力定义 JSON。
     *
     * @param entity 能力实体
     * @return 定义根节点
     */
    private JsonNode readDefinition(McpCapabilityEntity entity) {
        try {
            return objectMapper.readTree(entity.getDefinition());
        } catch (Exception e) {
            throw new IllegalStateException("能力定义解析失败：" + entity.getCapabilityCode(), e);
        }
    }

    /**
     * 构造失败结果。
     *
     * @param message 失败原因
     * @return isError=true 的调用结果
     */
    private McpSchema.CallToolResult errorResult(String message) {
        return McpSchema.CallToolResult.builder().isError(true).addTextContent(message).build();
    }
}
