package com.zjj.mcp.audit.service;

import com.zjj.mcp.audit.entity.McpAuditLogEntity;
import com.zjj.mcp.audit.pojo.dto.AuditQueryReq;
import com.zjj.mcp.common.apires.PageResult;

/**
 * 审计日志业务接口。
 *
 * @author zhoucx 2026/12/05
 */
public interface AuditService {

    /**
     * 写入一条审计日志，写入失败不抛异常（审计不能影响主流程）。
     *
     * @param entity 审计日志实体
     */
    void record(McpAuditLogEntity entity);

    /**
     * 分页查询审计日志。
     *
     * @param req 查询条件
     * @return 审计日志分页结果
     */
    PageResult<McpAuditLogEntity> pageAudits(AuditQueryReq req);

    /**
     * 按条件导出审计日志为 CSV 文本。
     *
     * @param req 查询条件
     * @return CSV 文本
     */
    String exportCsv(AuditQueryReq req);
}
