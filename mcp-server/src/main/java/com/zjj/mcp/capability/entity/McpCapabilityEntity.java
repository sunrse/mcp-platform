package com.zjj.mcp.capability.entity;

import lombok.Data;

import java.util.Date;

/**
 * 统一能力实体，对应 mcp_capability 表，Tool/Prompt/Resource/Skill 四类共表。
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class McpCapabilityEntity {

    private Long id;
    private String capabilityType;
    private String capabilityCode;
    private String name;
    private String description;
    private String category;
    /** 来源：BUILTIN 内置（代码注册中心同步，不可编辑）；USER 用户创建 */
    private String source;
    /** 能力定义 JSON，按类型不同结构 */
    private String definition;
    /** 生命周期：DRAFT/PUBLISHED/OFFLINE */
    private String lifecycle;
    /** 可见性：PRIVATE/PUBLIC */
    private String visibility;
    private Long ownerId;
    private Integer rateLimitPerMinute;
    private Date createTime;
    private Date updateTime;
}
