package com.zjj.mcp.audit.constant;

/**
 * 审计日志的常量：来源、结果与动作。
 *
 * @author zhoucx 2026/12/05
 */
public final class AuditConstant {

    /** 来源：后台管理面操作 */
    public static final String PHASE_ADMIN = "ADMIN";

    /** 来源：MCP 能力调用 */
    public static final String PHASE_MCP = "MCP";

    // 结果
    public static final String STATUS_SUCCESS = "SUCCESS";
    public static final String STATUS_FAILED = "FAILED";
    public static final String STATUS_DENIED = "DENIED";

    /** 动作：工具调用 */
    public static final String ACTION_CALL = "call";

    private AuditConstant() {
    }
}
