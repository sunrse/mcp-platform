package com.zjj.mcp.rbac.pojo.vo;

import lombok.Data;

/**
 * 权限点字典响应，用于角色编辑界面勾选。
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class PermissionRes {

    /** 权限点编码，如 user:read */
    private String permCode;

    /** 所属模块（中文） */
    private String module;

    /** 权限点说明 */
    private String description;
}
