package com.zjj.mcp.rbac.pojo.vo;

import lombok.Data;

import java.util.List;

/**
 * 当前登录用户信息响应。
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class CurrentUserRes {

    private Long userId;

    private String username;

    private String displayName;

    /** 当前用户拥有的后台权限点编码，前端据此控制菜单与按钮 */
    private List<String> permCodes;
}
