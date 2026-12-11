package com.zjj.mcp.rbac.controller;

import com.zjj.mcp.common.apires.ApiResponse;
import com.zjj.mcp.common.apires.PageResult;
import com.zjj.mcp.rbac.pojo.dto.ResetPasswordReq;
import com.zjj.mcp.rbac.pojo.dto.UserCreateReq;
import com.zjj.mcp.rbac.pojo.dto.UserUpdateReq;
import com.zjj.mcp.rbac.pojo.vo.UserRes;
import com.zjj.mcp.rbac.service.UserService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 后台用户管理接口。
 *
 * @author zhoucx 2026/12/05
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    @Autowired
    private UserService userService;

    /**
     * 分页查询用户。
     *
     * @param keyword 用户名或显示名的模糊匹配关键字，可为空
     * @param page    页码，从 1 开始，默认 1
     * @param size    每页条数，默认 10
     * @return 用户分页结果
     */
    @GetMapping
    public ApiResponse<PageResult<UserRes>> pageUsers(@RequestParam(required = false) String keyword,
                                                     @RequestParam(defaultValue = "1") int page,
                                                     @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.success(userService.pageUsers(keyword, page, size));
    }

    /**
     * 查询用户详情。
     *
     * @param id 用户ID
     * @return 用户详情
     */
    @GetMapping("/{id}")
    public ApiResponse<UserRes> getUser(@PathVariable Long id) {
        return ApiResponse.success(userService.getUser(id));
    }

    /**
     * 新增用户。
     *
     * @param req 新增用户请求
     * @return 新增后的用户详情
     */
    @PostMapping
    public ApiResponse<UserRes> createUser(@Valid @RequestBody UserCreateReq req) {
        return ApiResponse.success(userService.createUser(req));
    }

    /**
     * 修改用户。
     *
     * @param id  用户ID
     * @param req 修改用户请求
     * @return 修改后的用户详情
     */
    @PutMapping("/{id}")
    public ApiResponse<UserRes> updateUser(@PathVariable Long id, @Valid @RequestBody UserUpdateReq req) {
        return ApiResponse.success(userService.updateUser(id, req));
    }

    /**
     * 删除用户。
     *
     * @param id 用户ID
     * @return 空成功响应
     */
    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteUser(@PathVariable Long id) {
        userService.deleteUser(id);
        return ApiResponse.success();
    }

    /**
     * 重置用户密码。
     *
     * @param id  用户ID
     * @param req 重置密码请求
     * @return 空成功响应
     */
    @PutMapping("/{id}/password")
    public ApiResponse<Void> resetPassword(@PathVariable Long id, @Valid @RequestBody ResetPasswordReq req) {
        userService.resetPassword(id, req);
        return ApiResponse.success();
    }
}
