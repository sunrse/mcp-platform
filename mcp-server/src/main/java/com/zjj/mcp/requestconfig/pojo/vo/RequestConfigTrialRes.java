package com.zjj.mcp.requestconfig.pojo.vo;

import lombok.Data;

/**
 * HTTP 请求配置试调结果。
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class RequestConfigTrialRes {

    /** HTTP 响应状态码 */
    private Integer status;

    /** 本次试调耗时（毫秒） */
    private Long durationMs;

    /** 响应体原文，已截断 */
    private String body;
}
