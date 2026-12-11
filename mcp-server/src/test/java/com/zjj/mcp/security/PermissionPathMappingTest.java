package com.zjj.mcp.security;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link PermissionPathMapping} 单元测试。
 *
 * <p>核心约定：未登记的方法+路径必须匹配不到（调用方据此拒绝访问）。</p>
 *
 * @author zhoucx 2026/12/05
 */
class PermissionPathMappingTest {

    /**
     * 已登记接口按方法拿到对应权限点。
     */
    @Test
    void matchRegisteredPath() {
        Optional<PermissionPathMapping.PathRule> rule = PermissionPathMapping.match("GET", "/api/users/1");

        assertTrue(rule.isPresent());
        assertEquals(com.zjj.mcp.rbac.constant.PermissionConstant.USER_READ, rule.get().getPermCode());
    }

    /**
     * 只有登录要求、不需要权限点的接口返回空权限点。
     */
    @Test
    void matchLoginOnlyPath() {
        Optional<PermissionPathMapping.PathRule> rule = PermissionPathMapping.match("GET", "/api/auth/me");

        assertTrue(rule.isPresent());
        assertEquals(null, rule.get().getPermCode());
    }

    /**
     * 未登记的路径匹配不到，调用方必须拒绝。
     */
    @Test
    void notMatchUnknownPath() {
        assertFalse(PermissionPathMapping.match("GET", "/api/does-not-exist").isPresent());
    }

    /**
     * 路径已登记但方法未登记，同样匹配不到。
     */
    @Test
    void notMatchUnknownMethod() {
        // 审计日志只登记了 GET，删除操作不应被放行。
        assertFalse(PermissionPathMapping.match("DELETE", "/api/audits/1").isPresent());
    }
}
