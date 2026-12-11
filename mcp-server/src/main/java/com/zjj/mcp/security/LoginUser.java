package com.zjj.mcp.security;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 当前登录用户信息（只放身份，不放权限）。
 *
 * <p>权限点每次都查数据库，不放进 token，避免改权限后旧 token 仍然生效。</p>
 *
 * @author zhoucx 2026/12/05
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginUser {

    private Long userId;
    private String username;
    private String displayName;
}
