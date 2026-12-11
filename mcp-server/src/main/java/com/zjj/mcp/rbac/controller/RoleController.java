package com.zjj.mcp.rbac.controller;

import com.zjj.mcp.capability.pojo.CapabilityRef;
import com.zjj.mcp.capability.pojo.vo.CapabilityRes;
import com.zjj.mcp.common.apires.ApiResponse;
import com.zjj.mcp.rbac.pojo.dto.RoleSaveReq;
import com.zjj.mcp.rbac.pojo.vo.RoleRes;
import com.zjj.mcp.rbac.service.RoleService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 后台角色管理接口。
 *
 * @author zhoucx 2026/12/05
 */
@RestController
@RequestMapping("/api/roles")
public class RoleController {

    @Autowired
    private RoleService roleService;

    /**
     * 查询全部角色。
     *
     * @return 角色列表
     */
    @GetMapping
    public ApiResponse<List<RoleRes>> listRoles() {
        return ApiResponse.success(roleService.listRoles());
    }

    /**
     * 查询角色详情。
     *
     * @param id 角色ID
     * @return 角色详情
     */
    @GetMapping("/{id}")
    public ApiResponse<RoleRes> getRole(@PathVariable Long id) {
        return ApiResponse.success(roleService.getRole(id));
    }

    /**
     * 新增角色。
     *
     * @param req 角色保存请求
     * @return 新增后的角色详情
     */
    @PostMapping
    public ApiResponse<RoleRes> createRole(@Valid @RequestBody RoleSaveReq req) {
        return ApiResponse.success(roleService.createRole(req));
    }

    /**
     * 修改角色。
     *
     * @param id  角色ID
     * @param req 角色保存请求
     * @return 修改后的角色详情
     */
    @PutMapping("/{id}")
    public ApiResponse<RoleRes> updateRole(@PathVariable Long id, @Valid @RequestBody RoleSaveReq req) {
        return ApiResponse.success(roleService.updateRole(id, req));
    }

    /**
     * 删除角色。
     *
     * @param id 角色ID
     * @return 空成功响应
     */
    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteRole(@PathVariable Long id) {
        roleService.deleteRole(id);
        return ApiResponse.success();
    }

    /**
     * 查询角色已授权的 MCP 能力。
     *
     * @param id 角色ID
     * @return 能力引用列表
     */
    @GetMapping("/{id}/capabilities")
    public ApiResponse<List<CapabilityRef>> listRoleCapabilities(@PathVariable Long id) {
        return ApiResponse.success(roleService.listRoleCapabilities(id));
    }

    /**
     * 整体替换角色的 MCP 能力授权。
     *
     * @param id           角色ID
     * @param capabilities 能力引用列表
     * @return 空成功响应
     */
    @PutMapping("/{id}/capabilities")
    public ApiResponse<Void> saveRoleCapabilities(@PathVariable Long id,
                                                  @RequestBody List<CapabilityRef> capabilities) {
        roleService.saveRoleCapabilities(id, capabilities);
        return ApiResponse.success();
    }

    /**
     * 查询可授权给角色的全部已发布能力，用于角色编辑界面勾选。
     *
     * @return 能力列表
     */
    @GetMapping("/capabilities/options")
    public ApiResponse<List<CapabilityRes>> listGrantableCapabilities() {
        return ApiResponse.success(roleService.listGrantableCapabilities());
    }
}
