package com.zjj.mcp.requestconfig.pojo.vo;

import com.zjj.mcp.requestconfig.entity.McpRequestConfigEntity;
import lombok.Data;

import java.util.Date;

/**
 * HTTP 请求配置展示信息。
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class RequestConfigRes {

    /** 敏感字段掩码：请求头含认证信息，回显时统一替换为该串；等于该串表示「未修改，沿用原值」 */
    public static final String MASK = "******";

    private Long id;
    private String requestId;
    private String name;
    private String method;
    private String url;
    private String headers;
    private String bodyTemplate;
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

    /**
     * 把请求配置实体转换成响应。
     *
     * @param entity 请求配置实体
     * @return 请求配置响应
     */
    public static RequestConfigRes fromEntity(McpRequestConfigEntity entity) {
        RequestConfigRes res = new RequestConfigRes();
        res.setId(entity.getId());
        res.setRequestId(entity.getRequestId());
        res.setName(entity.getName());
        res.setMethod(entity.getMethod());
        res.setUrl(entity.getUrl());
        // 请求头库里是密文，不回显明文，统一掩码；用户不改则保存时沿用原值。
        res.setHeaders(entity.getHeaders() == null ? null : MASK);
        res.setBodyTemplate(entity.getBodyTemplate());
        res.setParamsDefault(entity.getParamsDefault());
        res.setConnectTimeoutMs(entity.getConnectTimeoutMs());
        res.setReadTimeoutMs(entity.getReadTimeoutMs());
        res.setDescription(entity.getDescription());
        res.setCategory(entity.getCategory());
        res.setLifecycle(entity.getLifecycle());
        res.setCreatorId(entity.getCreatorId());
        res.setCreateTime(entity.getCreateTime());
        res.setUpdateTime(entity.getUpdateTime());
        return res;
    }
}
