package com.zjj.mcp.builtin;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zjj.mcp.common.apires.CommonErrorCode;
import com.zjj.mcp.common.exception.BusinessException;
import org.springframework.ai.tool.ToolCallback;

import java.util.Collections;
import java.util.Map;

/**
 * 把 Spring AI {@link ToolCallback}（{@code @Tool} 注解方法）适配成 {@link BuiltinToolHandler}。
 *
 * <p>工具编码、说明、入参 schema 全部取自 {@link ToolCallback#getToolDefinition()}，展示名由来源类提供。</p>
 *
 * @author zhoucx 2026/12/05
 */
public final class AnnotatedToolHandler implements BuiltinToolHandler {

    private final ToolCallback callback;

    private final String displayName;

    private final ObjectMapper objectMapper;

    /**
     * 构造适配器。
     *
     * @param callback     注解工具回调
     * @param displayName  后台列表展示名
     * @param objectMapper MCP 服务端专用 ObjectMapper
     */
    public AnnotatedToolHandler(ToolCallback callback, String displayName, ObjectMapper objectMapper) {
        this.callback = callback;
        this.displayName = displayName;
        this.objectMapper = objectMapper;
    }

    @Override
    public String capabilityCode() {
        return callback.getToolDefinition().name();
    }

    @Override
    public String name() {
        return displayName;
    }

    @Override
    public String description() {
        return callback.getToolDefinition().description();
    }

    @Override
    public String inputSchema() {
        return callback.getToolDefinition().inputSchema();
    }

    @Override
    public Object execute(Map<String, Object> args) {
        try {
            // callback 返回的是 JSON 文本，读成 JsonNode 交回上层，避免被判成字符串后又被序列化出一层引号。
            String arguments = objectMapper.writeValueAsString(args == null ? Collections.emptyMap() : args);
            String result = callback.call(arguments);
            return result == null ? null : objectMapper.readTree(result);
        } catch (JsonProcessingException e) {
            throw new BusinessException(CommonErrorCode.SYSTEM_ERROR.getCode(), "内置工具参数序列化失败：" + capabilityCode());
        }
    }
}
