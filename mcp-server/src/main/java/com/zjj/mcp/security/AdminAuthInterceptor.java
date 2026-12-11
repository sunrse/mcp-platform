package com.zjj.mcp.security;

import com.zjj.mcp.common.apires.CommonErrorCode;
import com.zjj.mcp.common.exception.BusinessException;
import com.zjj.mcp.security.service.PermissionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Optional;

/**
 * 后台管理接口的登录与权限拦截器。
 *
 * <p>执行顺序：先解析 token 拿到登录人，再按 PermissionPathMapping 查出该接口需要的权限点，
 * 最后查数据库判断登录人有没有这个权限。没有登记的接口一律拒绝（宁可拒绝也不要漏放）。</p>
 *
 * @author zhoucx 2026/12/05
 */
@Component
public class AdminAuthInterceptor implements HandlerInterceptor {

    /** 请求头中 token 的前缀 */
    private static final String BEARER_PREFIX = "Bearer ";

    @Autowired
    private JwtTokenService jwtTokenService;

    @Autowired
    private PermissionService permissionService;

    /**
     * 在进入 Controller 之前校验登录与权限。
     *
     * @param request  当前请求
     * @param response 当前响应
     * @param handler  被调用的处理器
     * @return 校验通过返回 true
     * @throws BusinessException 未登录、token 非法或无权限时抛出
     */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        try {
            // 1、取出 Authorization 头里的 bearer token。
            String authorization = request.getHeader("Authorization");
            if (authorization == null || !authorization.startsWith(BEARER_PREFIX)) {
                throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
            }
            String token = authorization.substring(BEARER_PREFIX.length()).trim();

            // 2、解析 token，得到登录人并放进当前请求上下文供业务代码使用。
            LoginUser loginUser = jwtTokenService.parseToken(token);
            LoginUserContext.set(loginUser);

            // 3、查出当前请求需要的权限点，没登记的接口直接拒绝。
            String method = request.getMethod();
            String path = request.getRequestURI();
            Optional<PermissionPathMapping.PathRule> ruleOptional = PermissionPathMapping.match(method, path);
            if (ruleOptional.isEmpty()) {
                throw new BusinessException(CommonErrorCode.FORBIDDEN.getCode(),
                        "接口未登记权限映射：" + method + " " + path);
            }

            // 4、只需要登录、不需要权限点的接口直接放行。
            PermissionPathMapping.PathRule rule = ruleOptional.get();
            if (rule.getPermCode() == null) {
                return true;
            }

            // 5、校验登录人是否有该权限点。
            if (!permissionService.hasPermission(loginUser.getUserId(), rule.getPermCode())) {
                throw new BusinessException(CommonErrorCode.FORBIDDEN);
            }
            return true;
        } catch (RuntimeException exception) {
            // preHandle 抛异常时 Spring 不会回调 afterCompletion，这里必须自己清理，避免线程复用串号。
            LoginUserContext.clear();
            throw exception;
        }
    }

    /**
     * 请求处理完成后清理登录人上下文。
     *
     * @param request  当前请求
     * @param response 当前响应
     * @param handler  被调用的处理器
     * @param exception 处理过程中抛出的异常，正常结束时为 null
     */
    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception exception) {
        LoginUserContext.clear();
    }
}
