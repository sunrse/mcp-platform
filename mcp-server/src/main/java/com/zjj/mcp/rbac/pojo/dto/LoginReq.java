package com.zjj.mcp.rbac.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 后台登录请求。
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class LoginReq {

    /** 登录用户名 */
    @NotBlank(message = "用户名不能为空")
    private String username;

    /** 登录密码（明文，由服务端做 BCrypt 校验） */
    @NotBlank(message = "密码不能为空")
    private String password;
}
