package com.zjj.mcp.audit.pojo.dto;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.util.Date;

/**
 * 审计日志查询条件。
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class AuditQueryReq {

    /** 来源：ADMIN / MCP，为空表示不限 */
    private String phase;

    /** 操作人用户ID，为空表示不限 */
    private Long userId;

    /** 能力类型，为空表示不限 */
    private String capabilityType;

    /** 能力编码，为空表示不限 */
    private String capabilityCode;

    /** 结果：SUCCESS/FAILED/DENIED，为空表示不限 */
    private String status;

    /** 起始时间（含），为空表示不限 */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date startTime;

    /** 结束时间（含），为空表示不限 */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date endTime;

    /** 页码，从 1 开始 */
    private Integer page = 1;

    /** 每页条数 */
    private Integer size = 10;
}
