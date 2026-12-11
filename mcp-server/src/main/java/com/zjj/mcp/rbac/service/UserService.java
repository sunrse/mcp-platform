package com.zjj.mcp.rbac.service;

import com.zjj.mcp.common.apires.PageResult;
import com.zjj.mcp.rbac.pojo.dto.ResetPasswordReq;
import com.zjj.mcp.rbac.pojo.dto.UserCreateReq;
import com.zjj.mcp.rbac.pojo.dto.UserUpdateReq;
import com.zjj.mcp.rbac.pojo.vo.UserRes;

/**
 * 后台用户管理业务接口。
 *
 * @author zhoucx 2026/12/05
 */
public interface UserService {

    /**
     * 分页查询用户。
     *
     * @param keyword 用户名或显示名的模糊匹配关键字，可为空
     * @param page    页码，从 1 开始
     * @param size    每页条数
     * @return 分页结果
     */
    PageResult<UserRes> pageUsers(String keyword, int page, int size);

    /**
     * 查询用户详情。
     *
     * @param id 用户ID
     * @return 用户详情
     */
    UserRes getUser(Long id);

    /**
     * 新增用户。
     *
     * @param req 新增用户请求
     * @return 新增后的用户详情
     */
    UserRes createUser(UserCreateReq req);

    /**
     * 修改用户的显示名、启用状态与角色。
     *
     * @param id  用户ID
     * @param req 修改用户请求
     * @return 修改后的用户详情
     */
    UserRes updateUser(Long id, UserUpdateReq req);

    /**
     * 删除用户。
     *
     * @param id 用户ID
     */
    void deleteUser(Long id);

    /**
     * 重置用户密码。
     *
     * @param id  用户ID
     * @param req 重置密码请求
     */
    void resetPassword(Long id, ResetPasswordReq req);
}
