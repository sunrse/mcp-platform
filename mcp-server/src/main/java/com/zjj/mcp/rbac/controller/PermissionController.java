package com.zjj.mcp.rbac.controller;

import com.zjj.mcp.common.apires.ApiResponse;
import com.zjj.mcp.rbac.pojo.vo.PermissionRes;
import com.zjj.mcp.rbac.service.RoleService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 后台权限点字典接口。
 *
 * <p>只提供权限点清单给角色编辑界面勾选，不能增删改（权限点由代码常量在启动时同步）。</p>
 *
 * @author zhoucx 2026/12/05
 */
@RestController
@RequestMapping("/api/permissions")
public class PermissionController {

    @Autowired
    private RoleService roleService;

    /**
     * 查询全部权限点。
     *
     * @return 权限点列表
     */
    @GetMapping
    public ApiResponse<List<PermissionRes>> listPermissions() {
        return ApiResponse.success(roleService.listPermissions());
    }
}
