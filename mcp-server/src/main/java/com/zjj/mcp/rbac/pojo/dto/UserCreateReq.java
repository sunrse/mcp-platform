package com.zjj.mcp.rbac.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;

/**
 * 新增用户请求。
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class UserCreateReq {

    @NotBlank(message = "用户名不能为空")
    private String username;

    @NotBlank(message = "密码不能为空")
    private String password;

    /** 显示名称 */
    private String displayName;

    /** 是否启用：1 启用，0 禁用；为空按启用处理 */
    private Integer isEnabled;

    /** 要分配的角色编码列表 */
    private List<String> roleCodes;
}
