package com.zjj.mcp.capability.service.impl;

import com.zjj.mcp.capability.constant.CapabilityConstant;
import com.zjj.mcp.capability.entity.McpCapabilityEntity;
import com.zjj.mcp.capability.mapper.McpCapabilityMapper;
import com.zjj.mcp.capability.mapper.McpRoleCapabilityMapper;
import com.zjj.mcp.capability.service.CapabilityVisibilityService;
import com.zjj.mcp.rbac.constant.RbacConstant;
import com.zjj.mcp.rbac.mapper.McpUserRoleMapper;
import com.zjj.mcp.token.entity.McpUserTokenEntity;
import com.zjj.mcp.token.mapper.McpTokenCapabilityMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 运行时能力可见性判定实现类。
 *
 * @author zhoucx 2026/12/05
 */
@Service
public class CapabilityVisibilityServiceImpl implements CapabilityVisibilityService {

    @Autowired
    private McpCapabilityMapper capabilityMapper;

    @Autowired
    private McpRoleCapabilityMapper roleCapabilityMapper;

    @Autowired
    private McpTokenCapabilityMapper tokenCapabilityMapper;

    @Autowired
    private McpUserRoleMapper userRoleMapper;

    /**
     * 计算某个 Token 在某类型下可见的能力编码集合。
     *
     * @param capabilityType 能力类型
     * @param token          已通过校验的 Token 实体
     * @return 可见的能力编码集合
     */
    @Override
    public Set<String> visibleCodes(String capabilityType, McpUserTokenEntity token) {
        // 1、先取已发布能力集合，作为后续求交的基准。
        Set<String> published = publishedCodes(capabilityType);

        // 2、算该用户角色能力上限：内置 ADMIN 角色视为拥有全部已发布能力。
        List<String> roleCodes = userRoleMapper.selectRoleCodesByUserId(token.getUserId());
        boolean admin = roleCodes.contains(RbacConstant.ADMIN_ROLE_CODE);
        Set<String> roleAllowed = roleAllowedCodes(capabilityType, roleCodes, admin, published);
        if (roleAllowed.isEmpty()) {
            return new LinkedHashSet<String>();
        }

        // 3、Token 勾选子集：管理员未勾选任何能力时视为拥有全部，普通用户空勾选则看不到任何能力。
        Set<String> tokenCodes = new LinkedHashSet<String>(
                tokenCapabilityMapper.selectCodesByTokenAndType(token.getId(), capabilityType));
        if (tokenCodes.isEmpty() && !admin) {
            return new LinkedHashSet<String>();
        }
        Set<String> effectiveTokenCodes = admin && tokenCodes.isEmpty() ? published : tokenCodes;

        // 4、已发布 ∩ 角色上限 ∩ Token 子集，三者都满足才可见。
        Set<String> visible = new LinkedHashSet<String>();
        for (String code : published) {
            if (effectiveTokenCodes.contains(code) && roleAllowed.contains(code)) {
                visible.add(code);
            }
        }
        return visible;
    }

    /**
     * 判断某个能力对某个 Token 是否可见。
     *
     * @param capabilityType 能力类型
     * @param capabilityCode 能力编码
     * @param token          已通过校验的 Token 实体
     * @return true 表示可见
     */
    @Override
    public boolean isVisible(String capabilityType, String capabilityCode, McpUserTokenEntity token) {
        // 1、先判 Token 勾选：有勾选必须在勾选内；空勾选时管理员视为全部、普通用户视为无。避免每次都重算整个可见集。
        List<String> roleCodes = userRoleMapper.selectRoleCodesByUserId(token.getUserId());
        boolean admin = roleCodes.contains(RbacConstant.ADMIN_ROLE_CODE);
        List<String> tokenCodes = tokenCapabilityMapper.selectCodesByTokenAndType(token.getId(), capabilityType);
        if (tokenCodes.isEmpty()) {
            if (!admin) {
                return false;
            }
        } else if (!tokenCodes.contains(capabilityCode)) {
            return false;
        }

        // 2、再判是否已发布（按编码单行查询，不必拉全量已发布列表）。
        McpCapabilityEntity entity = capabilityMapper.selectByTypeAndCode(capabilityType, capabilityCode);
        if (entity == null || !CapabilityConstant.LIFECYCLE_PUBLISHED.equals(entity.getLifecycle())) {
            return false;
        }

        // 3、最后判角色上限：管理员视为拥有全部已发布能力。
        if (admin) {
            return true;
        }
        if (roleCodes.isEmpty()) {
            return false;
        }
        return roleCapabilityMapper.selectCodesByRoleCodes(capabilityType, roleCodes).contains(capabilityCode);
    }

    /**
     * 取某类型下已发布能力的编码集合。
     *
     * @param capabilityType 能力类型
     * @return 已发布能力编码集合
     */
    private Set<String> publishedCodes(String capabilityType) {
        Set<String> codes = new LinkedHashSet<String>();
        for (McpCapabilityEntity capability : capabilityMapper.selectPublishedByType(capabilityType)) {
            codes.add(capability.getCapabilityCode());
        }
        return codes;
    }

    /**
     * 计算某用户在某类型下的角色能力上限。
     *
     * @param capabilityType 能力类型
     * @param roleCodes      用户的已启用角色编码
     * @param admin          是否为内置管理员
     * @param published      已发布能力编码集合
     * @return 角色能力上限编码集合
     */
    private Set<String> roleAllowedCodes(String capabilityType, List<String> roleCodes, boolean admin,
                                         Set<String> published) {
        // 1、内置 ADMIN 角色视为拥有全部已发布能力，不依赖 mcp_role_capability 存量（与后台权限对 ADMIN 的处理一致）。
        if (admin) {
            return new LinkedHashSet<String>(published);
        }

        // 2、没有角色则没有上限。
        if (roleCodes.isEmpty()) {
            return new LinkedHashSet<String>();
        }

        // 3、其它角色取授权能力的并集。
        return new LinkedHashSet<String>(roleCapabilityMapper.selectCodesByRoleCodes(capabilityType, roleCodes));
    }
}
