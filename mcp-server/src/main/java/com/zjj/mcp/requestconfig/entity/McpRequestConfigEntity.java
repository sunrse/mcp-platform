package com.zjj.mcp.requestconfig.entity;

import lombok.Data;

import java.util.Date;

/**
 * HTTP 请求配置实体，对应 mcp_request_config 表。
 *
 * <p>DSL 的 http 步骤只能引用这里已发布的配置，不允许内联 url 与请求头。</p>
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class McpRequestConfigEntity {

    private Long id;
    /** 请求编码，DSL 的 http 步骤按它引用 */
    private String requestId;
    private String name;
    /** HTTP 方法：GET/POST/PUT/DELETE */
    private String method;
    /** 请求地址，支持 ${参数名} 占位 */
    private String url;
    /** 请求头 JSON 文本，AES 密文存放，执行时解密 */
    private String headers;
    /** 请求体模板，支持 ${参数名} 占位 */
    private String bodyTemplate;
    /** 默认参数 JSON 文本 */
    private String paramsDefault;
    private Integer connectTimeoutMs;
    private Integer readTimeoutMs;
    private String description;
    private String category;
    /** 生命周期：DRAFT/PUBLISHED/OFFLINE */
    private String lifecycle;
    private Long creatorId;
    private Date createTime;
    private Date updateTime;
}
