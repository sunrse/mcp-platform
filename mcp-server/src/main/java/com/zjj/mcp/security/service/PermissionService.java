package com.zjj.mcp.security.service;

import java.util.List;

/**
 * 后台权限判定业务接口。
 *
 * <p>权限点不缓存、不放进 token：每次请求都按当前数据库里的角色-权限关系实时判定，
 * 这样后台改了权限能立刻生效，不用等旧 token 过期。</p>
 *
 * @author zhoucx 2026/12/05
 */
public interface PermissionService {

    /**
     * 查询某个用户拥有的全部后台权限点编码。
     *
     * @param userId 用户ID
     * @return 权限点编码列表（已去重）
     */
    List<String> permCodesOfUser(Long userId);

    /**
     * 判断某个用户是否拥有指定权限点。
     *
     * @param userId   用户ID
     * @param permCode 权限点编码，如 user:read
     * @return 拥有返回 true，否则返回 false
     */
    boolean hasPermission(Long userId, String permCode);
}
