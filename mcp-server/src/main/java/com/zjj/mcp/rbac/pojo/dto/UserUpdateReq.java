package com.zjj.mcp.rbac.pojo.dto;

import lombok.Data;

import java.util.List;

/**
 * 修改用户请求（用户名、密码不可在此修改）。
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class UserUpdateReq {

    /** 显示名称 */
    private String displayName;

    /** 是否启用：1 启用，0 禁用 */
    private Integer isEnabled;

    /** 重新分配的角色编码列表 */
    private List<String> roleCodes;
}
