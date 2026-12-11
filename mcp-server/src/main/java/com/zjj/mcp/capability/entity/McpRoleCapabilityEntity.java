package com.zjj.mcp.capability.entity;

import lombok.Data;

import java.util.Date;

/**
 * 角色与能力的关联实体，对应 mcp_role_capability 表。
 *
 * <p>角色拥有的能力是该角色下用户能拿到能力的上限。</p>
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class McpRoleCapabilityEntity {

    private Long id;
    private String roleCode;
    private String capabilityType;
    private String capabilityCode;
    private Date createTime;
}
