package com.zjj.mcp.requestconfig.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * HTTP 请求配置新增/修改请求。
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class RequestConfigSaveReq {

    /** 请求编码，DSL 的 http 步骤按它引用，创建后不可改 */
    @NotBlank(message = "请求编码不能为空")
    private String requestId;

    /** 请求名称 */
    @NotBlank(message = "请求名称不能为空")
    private String name;

    /** HTTP 方法：GET/POST/PUT/DELETE */
    @NotBlank(message = "请求方法不能为空")
    private String method;

    /** 请求地址，支持 ${参数名} 占位 */
    @NotBlank(message = "请求地址不能为空")
    private String url;

    /** 请求头 JSON 文本，可为空 */
    private String headers;

    /** 请求体模板，可为空 */
    private String bodyTemplate;

    /** 默认参数 JSON 文本，可为空 */
    private String paramsDefault;

    /** 连接超时（毫秒），可为空用默认值 */
    private Integer connectTimeoutMs;

    /** 读取超时（毫秒），可为空用默认值 */
    private Integer readTimeoutMs;

    /** 请求说明 */
    private String description;

    /** 分类 */
    private String category;
}
