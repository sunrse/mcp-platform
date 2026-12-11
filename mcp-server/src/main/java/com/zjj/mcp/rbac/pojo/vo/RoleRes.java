package com.zjj.mcp.rbac.pojo.vo;

import lombok.Data;

import java.util.Date;
import java.util.List;

/**
 * 角色列表与详情响应。
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class RoleRes {

    private Long id;

    private String roleCode;

    private String roleName;

    private String description;

    /** 是否内置：1 内置（ADMIN）不可删除，0 业务自建 */
    private Integer isBuiltin;

    private Integer isEnabled;

    /** 已授权的权限点编码列表 */
    private List<String> permCodes;

    private Date createTime;
}
