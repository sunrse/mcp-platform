package com.zjj.mcp.rbac.service;

import com.zjj.mcp.rbac.pojo.dto.LoginReq;
import com.zjj.mcp.rbac.pojo.vo.CurrentUserRes;
import com.zjj.mcp.rbac.pojo.vo.LoginRes;

/**
 * 后台登录业务接口。
 *
 * @author zhoucx 2026/12/05
 */
public interface AuthService {

    /**
     * 账号密码登录，成功后返回后台访问 token。
     *
     * @param req 登录请求
     * @return 登录响应（含 token）
     */
    LoginRes login(LoginReq req);

    /**
     * 查询当前登录用户信息。
     *
     * @param userId 当前登录用户ID
     * @return 当前用户信息（含权限点列表）
     */
    CurrentUserRes currentUser(Long userId);
}
