package com.zjj.mcp.security.service.impl;

import com.zjj.mcp.rbac.constant.PermissionConstant;
import com.zjj.mcp.rbac.constant.RbacConstant;
import com.zjj.mcp.rbac.mapper.McpRolePermissionMapper;
import com.zjj.mcp.rbac.mapper.McpUserRoleMapper;
import com.zjj.mcp.rbac.pojo.PermissionDefine;
import com.zjj.mcp.security.service.PermissionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 后台权限判定业务实现类。
 *
 * @author zhoucx 2026/12/05
 */
@Service
public class PermissionServiceImpl implements PermissionService {

    @Autowired
    private McpUserRoleMapper userRoleMapper;

    @Autowired
    private McpRolePermissionMapper rolePermissionMapper;

    /**
     * 查询某个用户拥有的全部后台权限点编码。
     *
     * @param userId 用户ID
     * @return 权限点编码列表（已去重）
     */
    @Override
    public List<String> permCodesOfUser(Long userId) {
        // 1、查出用户拥用的已启用角色编码。
        List<String> roleCodes = userRoleMapper.selectRoleCodesByUserId(userId);
        if (roleCodes.isEmpty()) {
            return new ArrayList<String>();
        }

        // 2、内置 ADMIN 角色直接视为拥有全部权限点，不必依赖 mcp_role_permission 的存量数据。
        if (roleCodes.contains(RbacConstant.ADMIN_ROLE_CODE)) {
            List<String> allPermCodes = new ArrayList<String>();
            for (PermissionDefine define : PermissionConstant.ALL) {
                allPermCodes.add(define.getPermCode());
            }
            return allPermCodes;
        }

        // 3、其它角色把各自授权的权限点合并去重。
        Set<String> permCodeSet = new LinkedHashSet<String>();
        for (String roleCode : roleCodes) {
            permCodeSet.addAll(rolePermissionMapper.selectPermCodesByRoleCode(roleCode));
        }
        return new ArrayList<String>(permCodeSet);
    }

    /**
     * 判断某个用户是否拥有指定权限点。
     *
     * @param userId   用户ID
     * @param permCode 权限点编码
     * @return 拥有返回 true，否则返回 false
     */
    @Override
    public boolean hasPermission(Long userId, String permCode) {
        return permCodesOfUser(userId).contains(permCode);
    }
}
