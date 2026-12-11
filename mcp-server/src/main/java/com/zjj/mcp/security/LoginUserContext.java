package com.zjj.mcp.security;

/**
 * 保存当前请求的登录用户。
 *
 * <p>由 AdminAuthInterceptor 在请求开始时写入、请求结束时清理，业务代码通过
 * {@link #get()} 直接拿当前登录人。</p>
 *
 * @author zhoucx 2026/12/05
 */
public final class LoginUserContext {

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    /**
     * 保存当前登录用户。
     *
     * @param loginUser 登录用户
     */
    public static void set(LoginUser loginUser) {
        HOLDER.set(loginUser);
    }

    /**
     * 获取当前登录用户。
     *
     * @return 当前登录用户，未登录时返回 null
     */
    public static LoginUser get() {
        return HOLDER.get();
    }

    /**
     * 获取当前登录用户ID。
     *
     * @return 当前登录用户ID，未登录时返回 null
     */
    public static Long currentUserId() {
        LoginUser loginUser = HOLDER.get();
        return loginUser == null ? null : loginUser.getUserId();
    }

    /**
     * 清理当前登录用户，避免线程复用导致串号。
     */
    public static void clear() {
        HOLDER.remove();
    }

    private LoginUserContext() {
    }
}
