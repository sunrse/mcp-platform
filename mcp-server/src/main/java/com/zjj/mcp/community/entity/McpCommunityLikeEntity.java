package com.zjj.mcp.community.entity;

import lombok.Data;

import java.util.Date;

/**
 * 公开能力点赞实体，对应 mcp_community_like 表。
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class McpCommunityLikeEntity {

    private Long id;
    private Long userId;
    /** 对象类型：TOOL/PROMPT/RESOURCE/SKILL */
    private String targetType;
    /** 对象编码 */
    private String targetCode;
    private Date createTime;
}
