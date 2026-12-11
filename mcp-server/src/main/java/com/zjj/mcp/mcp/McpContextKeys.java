package com.zjj.mcp.mcp;

/**
 * MCP transport context 的键常量。
 *
 * <p>transport 的 contextExtractor 从请求头取出 Token 后放进这里，工具 handler 再从这里读回。</p>
 *
 * @author zhoucx 2026/12/05
 */
public final class McpContextKeys {

    /** Bearer Token 在 transport context 里的键 */
    public static final String TOKEN = "mcp.token";

    private McpContextKeys() {
    }
}
