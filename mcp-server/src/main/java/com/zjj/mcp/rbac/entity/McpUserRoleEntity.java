package com.zjj.mcp.rbac.entity;

import lombok.Data;

import java.util.Date;

/**
 * 用户与角色的关联实体，对应 mcp_user_role 表。
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class McpUserRoleEntity {

    private Long id;
    private Long userId;
    private String roleCode;
    private Date createTime;
}
