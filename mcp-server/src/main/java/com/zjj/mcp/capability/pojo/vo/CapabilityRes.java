package com.zjj.mcp.capability.pojo.vo;

import com.zjj.mcp.capability.entity.McpCapabilityEntity;
import lombok.Data;

import java.util.Date;

/**
 * 能力展示信息。
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class CapabilityRes {

    private Long id;
    private String capabilityType;
    private String capabilityCode;
    private String name;
    private String description;
    private String category;
    /** 来源：BUILTIN 内置 / USER 用户创建 */
    private String source;
    private String definition;
    /** 生命周期：DRAFT/PUBLISHED/OFFLINE */
    private String lifecycle;
    /** 可见性：PRIVATE/PUBLIC */
    private String visibility;
    private Long ownerId;
    private Integer rateLimitPerMinute;
    private Date createTime;
    private Date updateTime;

    /**
     * 把能力实体转换成能力响应。
     *
     * @param entity 能力实体
     * @return 能力响应
     */
    public static CapabilityRes fromEntity(McpCapabilityEntity entity) {
        CapabilityRes res = new CapabilityRes();
        res.setId(entity.getId());
        res.setCapabilityType(entity.getCapabilityType());
        res.setCapabilityCode(entity.getCapabilityCode());
        res.setName(entity.getName());
        res.setDescription(entity.getDescription());
        res.setCategory(entity.getCategory());
        res.setSource(entity.getSource());
        res.setDefinition(entity.getDefinition());
        res.setLifecycle(entity.getLifecycle());
        res.setVisibility(entity.getVisibility());
        res.setOwnerId(entity.getOwnerId());
        res.setRateLimitPerMinute(entity.getRateLimitPerMinute());
        res.setCreateTime(entity.getCreateTime());
        res.setUpdateTime(entity.getUpdateTime());
        return res;
    }
}
