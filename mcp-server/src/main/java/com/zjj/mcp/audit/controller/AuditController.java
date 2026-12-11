package com.zjj.mcp.audit.controller;

import com.zjj.mcp.audit.entity.McpAuditLogEntity;
import com.zjj.mcp.audit.pojo.dto.AuditQueryReq;
import com.zjj.mcp.audit.service.AuditService;
import com.zjj.mcp.common.apires.ApiResponse;
import com.zjj.mcp.common.apires.PageResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

/**
 * 后台审计日志查询接口。
 *
 * @author zhoucx 2026/12/05
 */
@RestController
@RequestMapping("/api/audits")
public class AuditController {

    @Autowired
    private AuditService auditService;

    /**
     * 按条件分页查询审计日志。
     *
     * @param req 查询条件
     * @return 审计日志分页结果
     */
    @GetMapping
    public ApiResponse<PageResult<McpAuditLogEntity>> pageAudits(@ModelAttribute AuditQueryReq req) {
        return ApiResponse.success(auditService.pageAudits(req));
    }

    /**
     * 按条件导出审计日志为 CSV。
     *
     * @param req 查询条件
     * @return CSV 文件
     */
    @GetMapping("/export")
    public ResponseEntity<byte[]> exportAudits(@ModelAttribute AuditQueryReq req) {
        // 前置 BOM，Excel 打开中文才不乱码。
        byte[] body = ("\uFEFF" + auditService.exportCsv(req)).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=audit-log.csv")
                .body(body);
    }
}
