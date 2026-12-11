package com.zjj.mcp.rbac.service.impl;

import com.zjj.mcp.capability.constant.CapabilityConstant;
import com.zjj.mcp.capability.entity.McpCapabilityEntity;
import com.zjj.mcp.capability.entity.McpRoleCapabilityEntity;
import com.zjj.mcp.capability.mapper.McpCapabilityMapper;
import com.zjj.mcp.capability.mapper.McpRoleCapabilityMapper;
import com.zjj.mcp.capability.pojo.CapabilityRef;
import com.zjj.mcp.capability.pojo.vo.CapabilityRes;
import com.zjj.mcp.common.apires.CommonErrorCode;
import com.zjj.mcp.common.exception.BusinessException;
import com.zjj.mcp.rbac.constant.PermissionConstant;
import com.zjj.mcp.rbac.constant.RbacConstant;
import com.zjj.mcp.rbac.entity.McpRoleEntity;
import com.zjj.mcp.rbac.mapper.McpRoleMapper;
import com.zjj.mcp.rbac.mapper.McpRolePermissionMapper;
import com.zjj.mcp.rbac.mapper.McpUserRoleMapper;
import com.zjj.mcp.rbac.pojo.PermissionDefine;
import com.zjj.mcp.rbac.pojo.dto.RoleSaveReq;
import com.zjj.mcp.rbac.pojo.vo.PermissionRes;
import com.zjj.mcp.rbac.pojo.vo.RoleRes;
import com.zjj.mcp.rbac.service.RoleService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * 后台角色管理业务实现类。
 *
 * @author zhoucx 2026/12/05
 */
@Service
public class RoleServiceImpl implements RoleService {

    @Autowired
    private McpRoleMapper roleMapper;

    @Autowired
    private McpRolePermissionMapper rolePermissionMapper;

    @Autowired
    private McpUserRoleMapper userRoleMapper;

    @Autowired
    private McpRoleCapabilityMapper roleCapabilityMapper;

    @Autowired
    private McpCapabilityMapper capabilityMapper;

    /**
     * 查询全部角色。
     *
     * @return 角色列表
     */
    @Override
    public List<RoleRes> listRoles() {
        // 1、查询全部角色（内置 ADMIN 排在最前）。
        List<McpRoleEntity> entityList = roleMapper.selectAll();

        // 2、转换成响应并补上已授权的权限点。
        List<RoleRes> resList = new ArrayList<RoleRes>();
        for (McpRoleEntity entity : entityList) {
            resList.add(convertToRoleRes(entity));
        }
        return resList;
    }

    /**
     * 查询角色详情。
     *
     * @param id 角色ID
     * @return 角色详情
     */
    @Override
    public RoleRes getRole(Long id) {
        McpRoleEntity role = roleMapper.selectById(id);
        if (role == null) {
            throw new BusinessException(CommonErrorCode.NOT_FOUND);
        }
        return convertToRoleRes(role);
    }

    /**
     * 新增角色。
     *
     * @param req 角色保存请求
     * @return 新增后的角色详情
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public RoleRes createRole(RoleSaveReq req) {
        // 1、参数校验：角色编码与角色名称必填。
        String roleCode = req.getRoleCode() == null ? "" : req.getRoleCode().trim();
        if (roleCode.isEmpty()) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "角色编码不能为空");
        }

        // 2、角色编码不能重复。
        if (roleMapper.selectByRoleCode(roleCode) != null) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "角色编码已存在");
        }

        // 3、保存角色，业务新建的角色 is_builtin 固定为 0。
        McpRoleEntity entity = new McpRoleEntity();
        entity.setRoleCode(roleCode);
        entity.setRoleName(req.getRoleName().trim());
        entity.setDescription(req.getDescription());
        entity.setIsBuiltin(RbacConstant.FLAG_NO);
        entity.setIsEnabled(req.getIsEnabled() == null ? RbacConstant.FLAG_YES : req.getIsEnabled());
        roleMapper.insert(entity);

        // 4、保存角色与权限点的关联。
        replaceRolePermissions(roleCode, req.getPermCodes());

        // 5、返回新增后的详情。
        return getRole(entity.getId());
    }

    /**
     * 修改角色。
     *
     * @param id  角色ID
     * @param req 角色保存请求
     * @return 修改后的角色详情
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public RoleRes updateRole(Long id, RoleSaveReq req) {
        // 1、确认角色存在。
        McpRoleEntity role = roleMapper.selectById(id);
        if (role == null) {
            throw new BusinessException(CommonErrorCode.NOT_FOUND);
        }

        // 2、内置角色（ADMIN）不允许修改，避免误删它的权限。
        if (RbacConstant.FLAG_YES.equals(role.getIsBuiltin())) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "内置角色不允许修改");
        }

        // 3、更新角色名称、说明与启用状态（角色编码创建后不可改）。
        McpRoleEntity update = new McpRoleEntity();
        update.setId(id);
        update.setRoleName(req.getRoleName().trim());
        update.setDescription(req.getDescription());
        update.setIsEnabled(req.getIsEnabled() == null ? role.getIsEnabled() : req.getIsEnabled());
        roleMapper.update(update);

        // 4、整体替换角色权限点。
        replaceRolePermissions(role.getRoleCode(), req.getPermCodes());

        // 5、返回最新详情。
        return getRole(id);
    }

    /**
     * 删除角色。
     *
     * @param id 角色ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteRole(Long id) {
        // 1、确认角色存在。
        McpRoleEntity role = roleMapper.selectById(id);
        if (role == null) {
            throw new BusinessException(CommonErrorCode.NOT_FOUND);
        }

        // 2、内置角色不允许删除。
        if (RbacConstant.FLAG_YES.equals(role.getIsBuiltin())) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "内置角色不允许删除");
        }

        // 3、还有用户在用的角色不允许删除。
        if (userRoleMapper.countByRoleCode(role.getRoleCode()) > 0) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "该角色下还有用户，请先移除用户再删除");
        }

        // 4、先清理角色的权限点与能力授权，再删角色。
        rolePermissionMapper.deleteByRoleCode(role.getRoleCode());
        roleCapabilityMapper.deleteByRoleCode(role.getRoleCode());
        roleMapper.deleteById(id);
    }

    /**
     * 查询全部权限点字典，用于角色编辑界面勾选。
     *
     * @return 权限点列表
     */
    @Override
    public List<PermissionRes> listPermissions() {
        // 权限点唯一事实源是 PermissionConstant.ALL，直接映射，不再依赖数据库字典表。
        List<PermissionRes> resList = new ArrayList<PermissionRes>();
        for (PermissionDefine define : PermissionConstant.ALL) {
            PermissionRes res = new PermissionRes();
            res.setPermCode(define.getPermCode());
            res.setModule(define.getModule());
            res.setDescription(define.getDescription());
            resList.add(res);
        }
        return resList;
    }

    /**
     * 查询角色已授权的 MCP 能力。
     *
     * @param roleId 角色ID
     * @return 能力引用列表
     */
    @Override
    public List<CapabilityRef> listRoleCapabilities(Long roleId) {
        // 1、确认角色存在。
        McpRoleEntity role = requireRole(roleId);

        // 2、查询角色已授权的能力并转换成能力引用。
        List<CapabilityRef> resList = new ArrayList<CapabilityRef>();
        for (McpRoleCapabilityEntity relation : roleCapabilityMapper.selectByRoleCode(role.getRoleCode())) {
            resList.add(new CapabilityRef(relation.getCapabilityType(), relation.getCapabilityCode()));
        }
        return resList;
    }

    /**
     * 整体替换角色的 MCP 能力授权（先删后插）。
     *
     * @param roleId       角色ID
     * @param capabilities 能力引用列表，可为空表示不授权
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveRoleCapabilities(Long roleId, List<CapabilityRef> capabilities) {
        // 1、确认角色存在，且不是内置角色。
        McpRoleEntity role = requireRole(roleId);
        if (RbacConstant.FLAG_YES.equals(role.getIsBuiltin())) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "内置角色不允许修改能力授权");
        }

        // 2、校验勾选的能力都存在。
        if (capabilities != null) {
            for (CapabilityRef capability : capabilities) {
                if (capability == null || capability.getCapabilityType() == null || capability.getCapabilityCode() == null) {
                    throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "能力授权项不能为空");
                }
                String type = capability.getCapabilityType().trim();
                String code = capability.getCapabilityCode().trim();
                if (capabilityMapper.selectByTypeAndCode(type, code) == null) {
                    throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "能力不存在：" + type + "/" + code);
                }
            }
        }

        // 3、整体替换角色能力授权。
        roleCapabilityMapper.deleteByRoleCode(role.getRoleCode());
        if (capabilities == null) {
            return;
        }
        for (CapabilityRef capability : capabilities) {
            roleCapabilityMapper.insert(role.getRoleCode(), capability.getCapabilityType().trim(),
                    capability.getCapabilityCode().trim());
        }
    }

    /**
     * 查询可授权给角色的全部已发布能力，用于角色编辑界面勾选。
     *
     * @return 能力列表
     */
    @Override
    public List<CapabilityRes> listGrantableCapabilities() {
        List<CapabilityRes> resList = new ArrayList<CapabilityRes>();
        for (String type : CapabilityConstant.ALL_TYPES) {
            for (McpCapabilityEntity entity : capabilityMapper.selectPublishedByType(type)) {
                resList.add(CapabilityRes.fromEntity(entity));
            }
        }
        return resList;
    }

    /**
     * 按主键查询角色，不存在时抛 404。
     *
     * @param id 角色ID
     * @return 角色实体
     */
    private McpRoleEntity requireRole(Long id) {
        McpRoleEntity role = roleMapper.selectById(id);
        if (role == null) {
            throw new BusinessException(CommonErrorCode.NOT_FOUND);
        }
        return role;
    }

    /**
     * 整体替换角色与权限点的关联（先删后插）。
     *
     * @param roleCode  角色编码
     * @param permCodes 权限点编码列表，可为空表示不授权
     */
    private void replaceRolePermissions(String roleCode, List<String> permCodes) {
        rolePermissionMapper.deleteByRoleCode(roleCode);
        if (permCodes == null) {
            return;
        }
        for (String permCode : permCodes) {
            if (permCode != null && !permCode.trim().isEmpty()) {
                rolePermissionMapper.insert(roleCode, permCode.trim());
            }
        }
    }

    /**
     * 把角色实体转换成角色响应，并补齐已授权的权限点。
     *
     * @param entity 角色实体
     * @return 角色响应
     */
    private RoleRes convertToRoleRes(McpRoleEntity entity) {
        RoleRes res = new RoleRes();
        res.setId(entity.getId());
        res.setRoleCode(entity.getRoleCode());
        res.setRoleName(entity.getRoleName());
        res.setDescription(entity.getDescription());
        res.setIsBuiltin(entity.getIsBuiltin());
        res.setIsEnabled(entity.getIsEnabled());
        res.setPermCodes(rolePermissionMapper.selectPermCodesByRoleCode(entity.getRoleCode()));
        res.setCreateTime(entity.getCreateTime());
        return res;
    }
}
