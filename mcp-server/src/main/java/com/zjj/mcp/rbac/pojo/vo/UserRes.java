package com.zjj.mcp.rbac.pojo.vo;

import lombok.Data;

import java.util.Date;
import java.util.List;

/**
 * 用户列表与详情响应。
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class UserRes {

    private Long id;

    private String username;

    private String displayName;

    private Integer isEnabled;

    /** 已分配的角色编码列表 */
    private List<String> roleCodes;

    private Date createTime;
}
