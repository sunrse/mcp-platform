package com.zjj.mcp.rbac.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;

/**
 * 新增或修改角色请求。
 *
 * <p>创建时用 roleCode；修改时忽略 roleCode（角色编码创建后不可改）。</p>
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class RoleSaveReq {

    /** 角色编码，仅创建时使用 */
    private String roleCode;

    @NotBlank(message = "角色名称不能为空")
    private String roleName;

    /** 角色说明 */
    private String description;

    /** 是否启用：1 启用，0 禁用；为空按启用处理 */
    private Integer isEnabled;

    /** 该角色拥有的权限点编码列表，整体替换 */
    private List<String> permCodes;
}
