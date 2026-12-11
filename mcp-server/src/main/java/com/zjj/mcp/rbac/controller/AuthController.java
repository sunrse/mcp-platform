package com.zjj.mcp.rbac.controller;

import com.zjj.mcp.common.apires.ApiResponse;
import com.zjj.mcp.rbac.pojo.dto.LoginReq;
import com.zjj.mcp.rbac.pojo.vo.CurrentUserRes;
import com.zjj.mcp.rbac.pojo.vo.LoginRes;
import com.zjj.mcp.rbac.service.AuthService;
import com.zjj.mcp.security.LoginUserContext;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 后台登录接口。
 *
 * @author zhoucx 2026/12/05
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @Autowired
    private AuthService authService;

    /**
     * 账号密码登录。
     *
     * @param req 登录请求，包含用户名与密码
     * @return 登录响应，包含后台访问 token
     */
    @PostMapping("/login")
    public ApiResponse<LoginRes> login(@Valid @RequestBody LoginReq req) {
        return ApiResponse.success(authService.login(req));
    }

    /**
     * 查询当前登录用户信息。
     *
     * @return 当前登录用户信息，包含其拥有的权限点
     */
    @GetMapping("/me")
    public ApiResponse<CurrentUserRes> currentUser() {
        return ApiResponse.success(authService.currentUser(LoginUserContext.currentUserId()));
    }
}
