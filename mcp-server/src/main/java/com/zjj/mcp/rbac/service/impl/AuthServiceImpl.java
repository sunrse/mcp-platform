package com.zjj.mcp.rbac.service.impl;

import com.zjj.mcp.common.apires.CommonErrorCode;
import com.zjj.mcp.common.exception.BusinessException;
import com.zjj.mcp.rbac.constant.RbacConstant;
import com.zjj.mcp.rbac.entity.McpUserEntity;
import com.zjj.mcp.rbac.mapper.McpUserMapper;
import com.zjj.mcp.rbac.pojo.dto.LoginReq;
import com.zjj.mcp.rbac.pojo.vo.CurrentUserRes;
import com.zjj.mcp.rbac.pojo.vo.LoginRes;
import com.zjj.mcp.rbac.service.AuthService;
import com.zjj.mcp.security.JwtTokenService;
import com.zjj.mcp.security.LoginUser;
import com.zjj.mcp.security.service.PermissionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * 后台登录业务实现类。
 *
 * @author zhoucx 2026/12/05
 */
@Service
public class AuthServiceImpl implements AuthService {

    @Autowired
    private McpUserMapper userMapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenService jwtTokenService;

    @Autowired
    private PermissionService permissionService;

    /**
     * 账号密码登录，成功后返回后台访问 token。
     *
     * @param req 登录请求
     * @return 登录响应（含 token）
     */
    @Override
    public LoginRes login(LoginReq req) {
        // 1、按用户名查用户；查不到和密码错误用同一句提示，避免暴露账号是否存在。
        McpUserEntity user = userMapper.selectByUsername(req.getUsername().trim());
        if (user == null || !passwordEncoder.matches(req.getPassword(), user.getPasswordHash())) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "用户名或密码错误");
        }

        // 2、被禁用的账号不允许登录。
        if (!RbacConstant.FLAG_YES.equals(user.getIsEnabled())) {
            throw new BusinessException(CommonErrorCode.FORBIDDEN.getCode(), "账号已被禁用，请联系管理员");
        }

        // 3、生成后台访问 token。
        LoginUser loginUser = new LoginUser(user.getId(), user.getUsername(), user.getDisplayName());
        String token = jwtTokenService.createToken(loginUser);

        // 4、组装登录响应。
        LoginRes res = new LoginRes();
        res.setToken(token);
        res.setUserId(user.getId());
        res.setUsername(user.getUsername());
        res.setDisplayName(user.getDisplayName());
        return res;
    }

    /**
     * 查询当前登录用户信息。
     *
     * @param userId 当前登录用户ID
     * @return 当前用户信息（含权限点列表）
     */
    @Override
    public CurrentUserRes currentUser(Long userId) {
        // 1、按ID查用户，用户可能已被删除。
        McpUserEntity user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
        }

        // 2、查询用户拥有的后台权限点。
        CurrentUserRes res = new CurrentUserRes();
        res.setUserId(user.getId());
        res.setUsername(user.getUsername());
        res.setDisplayName(user.getDisplayName());
        res.setPermCodes(permissionService.permCodesOfUser(user.getId()));
        return res;
    }
}
