package com.zjj.mcp.me.pojo;

import com.zjj.mcp.capability.pojo.CapabilityRef;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.Date;
import java.util.List;

/**
 * 用户自助创建 Token 请求（归属用户固定为当前登录人）。
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class MeTokenCreateReq {

    /** Token 名称 */
    @NotBlank(message = "Token 名称不能为空")
    private String tokenName;

    /** 过期时间，为空表示永不过期 */
    private Date expireTime;

    /** 勾选的能力子集，必须落在当前登录人角色能力上限之内；可为空 */
    private List<CapabilityRef> capabilities;
}
