package com.zjj.mcp.rbac.pojo.vo;

import lombok.Data;

/**
 * 后台登录响应。
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class LoginRes {

    /** 后台访问 token，后续请求放在 Authorization: Bearer 头里 */
    private String token;

    private Long userId;

    private String username;

    private String displayName;
}
