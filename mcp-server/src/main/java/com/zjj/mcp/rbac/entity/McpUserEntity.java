package com.zjj.mcp.rbac.entity;

import lombok.Data;

import java.util.Date;

/**
 * 后台用户实体，对应 mcp_user 表。
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class McpUserEntity {

    private Long id;
    private String username;
    private String passwordHash;
    private String displayName;
    private Integer isEnabled;
    private Date createTime;
    private Date updateTime;
}
