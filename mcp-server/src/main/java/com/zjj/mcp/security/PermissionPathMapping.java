package com.zjj.mcp.security;

import lombok.AllArgsConstructor;
import lombok.Data;
import org.springframework.util.AntPathMatcher;

import java.util.List;
import java.util.Optional;

/**
 * 后台接口到权限点的映射表。
 *
 * <p>把映射集中写在一处，而不是在每个 Controller 上散点判断，新增接口时必须在这里登记，
 * 否则 AdminAuthInterceptor 会直接拒绝并打印提示。</p>
 *
 * @author zhoucx 2026/12/05
 */
public final class PermissionPathMapping {

    private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();

    /** 规则表，从上往下匹配，命中第一条即返回 */
    private static final List<PathRule> RULES = List.of(
            // 登录用户自己的信息：只要登录就能看，不需要额外权限点
            new PathRule("GET", "/api/auth/**", null),

            // 用户自助的 MCP 配置与 Token 管理：只要登录，服务内再校验归属
            new PathRule("GET", "/api/me/**", null),
            new PathRule("POST", "/api/me/**", null),
            new PathRule("PUT", "/api/me/**", null),
            new PathRule("DELETE", "/api/me/**", null),

            // 用户管理
            new PathRule("GET", "/api/users/**", com.zjj.mcp.rbac.constant.PermissionConstant.USER_READ),
            new PathRule("POST", "/api/users/**", com.zjj.mcp.rbac.constant.PermissionConstant.USER_WRITE),
            new PathRule("PUT", "/api/users/**", com.zjj.mcp.rbac.constant.PermissionConstant.USER_WRITE),
            new PathRule("DELETE", "/api/users/**", com.zjj.mcp.rbac.constant.PermissionConstant.USER_WRITE),

            // 角色管理
            new PathRule("GET", "/api/roles/**", com.zjj.mcp.rbac.constant.PermissionConstant.ROLE_READ),
            new PathRule("POST", "/api/roles/**", com.zjj.mcp.rbac.constant.PermissionConstant.ROLE_WRITE),
            new PathRule("PUT", "/api/roles/**", com.zjj.mcp.rbac.constant.PermissionConstant.ROLE_WRITE),
            new PathRule("DELETE", "/api/roles/**", com.zjj.mcp.rbac.constant.PermissionConstant.ROLE_WRITE),

            // Token 管理
            new PathRule("GET", "/api/tokens/**", com.zjj.mcp.rbac.constant.PermissionConstant.TOKEN_READ),
            new PathRule("POST", "/api/tokens/**", com.zjj.mcp.rbac.constant.PermissionConstant.TOKEN_WRITE),
            new PathRule("PUT", "/api/tokens/**", com.zjj.mcp.rbac.constant.PermissionConstant.TOKEN_WRITE),
            new PathRule("DELETE", "/api/tokens/**", com.zjj.mcp.rbac.constant.PermissionConstant.TOKEN_WRITE),

            // 能力管理
            new PathRule("GET", "/api/capabilities/**", com.zjj.mcp.rbac.constant.PermissionConstant.CAPABILITY_READ),
            new PathRule("POST", "/api/capabilities/**", com.zjj.mcp.rbac.constant.PermissionConstant.CAPABILITY_WRITE),
            new PathRule("PUT", "/api/capabilities/**", com.zjj.mcp.rbac.constant.PermissionConstant.CAPABILITY_WRITE),
            new PathRule("DELETE", "/api/capabilities/**", com.zjj.mcp.rbac.constant.PermissionConstant.CAPABILITY_WRITE),

            // 数据源管理
            new PathRule("GET", "/api/datasources/**", com.zjj.mcp.rbac.constant.PermissionConstant.DATASOURCE_READ),
            new PathRule("POST", "/api/datasources/**", com.zjj.mcp.rbac.constant.PermissionConstant.DATASOURCE_WRITE),
            new PathRule("PUT", "/api/datasources/**", com.zjj.mcp.rbac.constant.PermissionConstant.DATASOURCE_WRITE),
            new PathRule("DELETE", "/api/datasources/**", com.zjj.mcp.rbac.constant.PermissionConstant.DATASOURCE_WRITE),

            // 请求配置管理
            new PathRule("GET", "/api/request-configs/**", com.zjj.mcp.rbac.constant.PermissionConstant.REQUEST_CONFIG_READ),
            new PathRule("POST", "/api/request-configs/**", com.zjj.mcp.rbac.constant.PermissionConstant.REQUEST_CONFIG_WRITE),
            new PathRule("PUT", "/api/request-configs/**", com.zjj.mcp.rbac.constant.PermissionConstant.REQUEST_CONFIG_WRITE),
            new PathRule("DELETE", "/api/request-configs/**", com.zjj.mcp.rbac.constant.PermissionConstant.REQUEST_CONFIG_WRITE),

            // 审计日志
            new PathRule("GET", "/api/audits/**", com.zjj.mcp.rbac.constant.PermissionConstant.AUDIT_READ),

            // 能力广场
            new PathRule("GET", "/api/community/**", com.zjj.mcp.rbac.constant.PermissionConstant.COMMUNITY_READ),
            new PathRule("POST", "/api/community/**", com.zjj.mcp.rbac.constant.PermissionConstant.COMMUNITY_WRITE),
            new PathRule("DELETE", "/api/community/**", com.zjj.mcp.rbac.constant.PermissionConstant.COMMUNITY_WRITE),

            // 权限点字典：只用于角色编辑界面勾选，读权限即可
            new PathRule("GET", "/api/permissions/**", com.zjj.mcp.rbac.constant.PermissionConstant.ROLE_READ));

    /**
     * 查找请求对应的权限规则。
     *
     * @param httpMethod HTTP 方法，如 GET
     * @param path       请求路径，如 /api/users/1
     * @return 命中的规则；返回空表示该接口没有登记，调用方应当拒绝访问
     */
    public static Optional<PathRule> match(String httpMethod, String path) {
        for (PathRule rule : RULES) {
            if (rule.getHttpMethod().equalsIgnoreCase(httpMethod) && PATH_MATCHER.match(rule.getPathPattern(), path)) {
                return Optional.of(rule);
            }
        }
        return Optional.empty();
    }

    private PermissionPathMapping() {
    }

    /**
     * 一条映射规则。
     */
    @Data
    @AllArgsConstructor
    public static class PathRule {

        /** HTTP 方法 */
        private String httpMethod;

        /** 路径匹配表达式 */
        private String pathPattern;

        /** 需要的权限点编码；为 null 表示只要求登录 */
        private String permCode;
    }
}
