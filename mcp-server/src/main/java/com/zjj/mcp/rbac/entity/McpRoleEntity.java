package com.zjj.mcp.rbac.entity;

import lombok.Data;

import java.util.Date;

/**
 * 角色实体，对应 mcp_role 表。
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class McpRoleEntity {

    private Long id;
    private String roleCode;
    private String roleName;
    private String description;
    private Integer isBuiltin;
    private Integer isEnabled;
    private Date createTime;
    private Date updateTime;
}
