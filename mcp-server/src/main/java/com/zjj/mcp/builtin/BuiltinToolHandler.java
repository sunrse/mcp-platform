package com.zjj.mcp.builtin;

import java.util.Map;

/**
 * 内置工具处理器接口。
 *
 * <p>实现类的代码就是内置工具的唯一事实源：工具名、说明、入参 schema 与执行逻辑都由实现类提供，
 * 启动时由 {@link BuiltinCapabilityRunner} 同步到 mcp_capability 表。</p>
 *
 * @author zhoucx 2026/12/05
 */
public interface BuiltinToolHandler {

    /**
     * 工具编码，即 MCP 客户端看到的名字。
     *
     * @return 工具编码
     */
    String capabilityCode();

    /**
     * 工具名称。
     *
     * @return 工具名称
     */
    String name();

    /**
     * 工具说明，会下发给 MCP 客户端。
     *
     * @return 工具说明
     */
    String description();

    /**
     * 工具入参 schema，JSON 文本。
     *
     * @return JSON Schema 文本
     */
    String inputSchema();

    /**
     * 执行工具。
     *
     * @param args 工具入参
     * @return 执行结果，最终由 adapter 序列化为文本返回
     */
    Object execute(Map<String, Object> args);
}
