package com.zjj.mcp.rbac.pojo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 权限点的定义信息，用于把代码里写死的权限点同步到数据库。
 *
 * @author zhoucx 2026/12/05
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PermissionDefine {

    /** 权限点编码，格式为 资源:操作，如 user:read */
    private String permCode;

    /** 资源名 */
    private String resource;

    /** 操作名 */
    private String action;

    /** 所属模块（中文，用于后台展示） */
    private String module;

    /** 权限点说明 */
    private String description;
}
