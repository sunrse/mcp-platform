package com.zjj.mcp.audit.service.impl;

import com.zjj.mcp.audit.entity.McpAuditLogEntity;
import com.zjj.mcp.audit.mapper.McpAuditLogMapper;
import com.zjj.mcp.audit.pojo.dto.AuditQueryReq;
import com.zjj.mcp.audit.service.AuditService;
import com.zjj.mcp.common.apires.PageResult;
import com.zjj.mcp.common.trace.TraceIdFilter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

/**
 * 审计日志业务实现类。
 *
 * @author zhoucx 2026/12/05
 */
@Service
public class AuditServiceImpl implements AuditService {

    private static final Logger logger = LoggerFactory.getLogger(AuditServiceImpl.class);

    /** error_message 列的字符上限 */
    private static final int MAX_ERROR_MESSAGE_LENGTH = 500;

    /** 每页最多允许查询的条数 */
    private static final int MAX_PAGE_SIZE = 100;

    /** 单次导出最多导出的条数，避免一次拉爆内存 */
    private static final int MAX_EXPORT_ROWS = 10000;

    @Autowired
    private McpAuditLogMapper auditLogMapper;

    /**
     * 写入一条审计日志，写入失败只告警不影响主流程。
     *
     * @param entity 审计日志实体
     */
    @Override
    public void record(McpAuditLogEntity entity) {
        try {
            // 1、traceId 缺失时补当前请求的编号，便于和日志对齐。
            if (entity.getTraceId() == null || entity.getTraceId().isEmpty()) {
                entity.setTraceId(TraceIdFilter.currentTraceId());
            }

            // 2、截断超长字段，避免超列宽导致写入失败。
            entity.setErrorMessage(truncate(entity.getErrorMessage(), MAX_ERROR_MESSAGE_LENGTH));

            // 3、落库。
            auditLogMapper.insert(entity);
        } catch (Exception exception) {
            logger.warn("审计日志写入失败：phase={}，capability={}，原因={}",
                    entity.getPhase(), entity.getCapabilityCode(), exception.getMessage());
        }
    }

    /**
     * 分页查询审计日志。
     *
     * @param req 查询条件
     * @return 审计日志分页结果
     */
    @Override
    public PageResult<McpAuditLogEntity> pageAudits(AuditQueryReq req) {
        // 1、校验并纠正分页参数。
        int page = req.getPage() == null || req.getPage() < 1 ? 1 : req.getPage();
        int size = req.getSize() == null || req.getSize() < 1 ? 10 : Math.min(req.getSize(), MAX_PAGE_SIZE);

        // 2、查总数与当前页数据。
        long total = auditLogMapper.countPage(req.getPhase(), req.getUserId(), req.getCapabilityType(),
                req.getCapabilityCode(), req.getStatus(), req.getStartTime(), req.getEndTime());
        List<McpAuditLogEntity> list = auditLogMapper.selectPage(req.getPhase(), req.getUserId(),
                req.getCapabilityType(), req.getCapabilityCode(), req.getStatus(), req.getStartTime(),
                req.getEndTime(), (page - 1) * size, size);
        return new PageResult<McpAuditLogEntity>(total, list);
    }

    /**
     * 按条件导出审计日志为 CSV 文本。
     *
     * @param req 查询条件
     * @return CSV 文本
     */
    @Override
    public String exportCsv(AuditQueryReq req) {
        // 1、一次性取符合条件的记录（有上限兜底）。
        List<McpAuditLogEntity> list = auditLogMapper.selectPage(req.getPhase(), req.getUserId(),
                req.getCapabilityType(), req.getCapabilityCode(), req.getStatus(), req.getStartTime(),
                req.getEndTime(), 0, MAX_EXPORT_ROWS);

        // 2、拼表头与数据行。
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        StringBuilder csv = new StringBuilder();
        csv.append("id,traceId,phase,userName,tokenPrefix,capabilityType,capabilityCode,action,status,"
                + "durationMs,errorCode,errorMessage,createTime\n");
        for (McpAuditLogEntity entity : list) {
            csv.append(entity.getId()).append(',')
                    .append(cell(entity.getTraceId())).append(',')
                    .append(cell(entity.getPhase())).append(',')
                    .append(cell(entity.getUserName())).append(',')
                    .append(cell(entity.getTokenPrefix())).append(',')
                    .append(cell(entity.getCapabilityType())).append(',')
                    .append(cell(entity.getCapabilityCode())).append(',')
                    .append(cell(entity.getAction())).append(',')
                    .append(cell(entity.getStatus())).append(',')
                    .append(entity.getDurationMs() == null ? "" : entity.getDurationMs()).append(',')
                    .append(cell(entity.getErrorCode())).append(',')
                    .append(cell(entity.getErrorMessage())).append(',')
                    .append(entity.getCreateTime() == null ? "" : dateFormat.format(entity.getCreateTime()))
                    .append('\n');
        }
        return csv.toString();
    }

    /**
     * CSV 单元格转义：用双引号包裹，内部双引号翻倍，并防止公式注入。
     *
     * @param value 原始值
     * @return 转义后的单元格
     */
    private String cell(String value) {
        if (value == null) {
            return "";
        }
        // 防 CSV 公式注入：Excel 会把 = + - @ 开头的单元格当公式执行，前置单引号转为文本。
        String safe = value;
        if (!safe.isEmpty() && "=+-@\t\r".indexOf(safe.charAt(0)) >= 0) {
            safe = "'" + safe;
        }
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }

    /**
     * 截断字符串到指定长度。
     *
     * @param value     原字符串
     * @param maxLength 最大长度
     * @return 截断后的字符串
     */
    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}
