package com.zjj.mcp.rbac.entity;

import lombok.Data;

import java.util.Date;

/**
 * 角色与权限点的关联实体，对应 mcp_role_permission 表。
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class McpRolePermissionEntity {

    private Long id;
    private String roleCode;
    private String permCode;
    private Date createTime;
}
