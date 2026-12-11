package com.zjj.mcp.rbac.service;

import com.zjj.mcp.capability.pojo.CapabilityRef;
import com.zjj.mcp.capability.pojo.vo.CapabilityRes;
import com.zjj.mcp.rbac.pojo.dto.RoleSaveReq;
import com.zjj.mcp.rbac.pojo.vo.PermissionRes;
import com.zjj.mcp.rbac.pojo.vo.RoleRes;

import java.util.List;

/**
 * 后台角色管理业务接口。
 *
 * @author zhoucx 2026/12/05
 */
public interface RoleService {

    /**
     * 查询全部角色。
     *
     * @return 角色列表
     */
    List<RoleRes> listRoles();

    /**
     * 查询角色详情。
     *
     * @param id 角色ID
     * @return 角色详情
     */
    RoleRes getRole(Long id);

    /**
     * 新增角色。
     *
     * @param req 角色保存请求
     * @return 新增后的角色详情
     */
    RoleRes createRole(RoleSaveReq req);

    /**
     * 修改角色。
     *
     * @param id  角色ID
     * @param req 角色保存请求
     * @return 修改后的角色详情
     */
    RoleRes updateRole(Long id, RoleSaveReq req);

    /**
     * 删除角色。
     *
     * @param id 角色ID
     */
    void deleteRole(Long id);

    /**
     * 查询全部权限点字典，用于角色编辑界面勾选。
     *
     * @return 权限点列表
     */
    List<PermissionRes> listPermissions();

    /**
     * 查询角色已授权的 MCP 能力。
     *
     * @param roleId 角色ID
     * @return 能力引用列表
     */
    List<CapabilityRef> listRoleCapabilities(Long roleId);

    /**
     * 整体替换角色的 MCP 能力授权（先删后插）。
     *
     * @param roleId       角色ID
     * @param capabilities 能力引用列表，可为空表示不授权
     */
    void saveRoleCapabilities(Long roleId, List<CapabilityRef> capabilities);

    /**
     * 查询可授权给角色的全部已发布能力，用于角色编辑界面勾选。
     *
     * @return 能力列表
     */
    List<CapabilityRes> listGrantableCapabilities();
}
