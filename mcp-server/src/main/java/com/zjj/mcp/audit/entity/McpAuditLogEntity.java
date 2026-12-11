package com.zjj.mcp.audit.entity;

import lombok.Data;

import java.util.Date;

/**
 * 审计日志实体，对应 mcp_audit_log 表。
 *
 * <p>后台操作与 MCP 调用共用一张表，用 phase 区分；请求参数需脱敏并截断。</p>
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class McpAuditLogEntity {

    private Long id;
    /** 链路编号，与日志 MDC 里的 traceId 一致 */
    private String traceId;
    /** 来源：ADMIN 后台操作 / MCP 能力调用 */
    private String phase;
    private Long userId;
    private String userName;
    private Long tokenId;
    /** Token 前 8 位，便于定位是哪把 Token */
    private String tokenPrefix;
    private String capabilityType;
    private String capabilityCode;
    private String capabilityName;
    /** 动作：list/call/get/read 或后台的 HTTP 方法 */
    private String action;
    private String requestParams;
    /** 结果：SUCCESS/FAILED/DENIED */
    private String status;
    private Long durationMs;
    private String errorCode;
    private String errorMessage;
    private String clientIp;
    private Date createTime;
}
