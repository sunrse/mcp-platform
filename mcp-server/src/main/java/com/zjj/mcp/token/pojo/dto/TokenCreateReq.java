package com.zjj.mcp.token.pojo.dto;

import com.zjj.mcp.capability.pojo.CapabilityRef;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.Date;
import java.util.List;

/**
 * 创建 MCP Token 请求。
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class TokenCreateReq {

    /** 所属用户ID */
    @NotNull(message = "所属用户不能为空")
    private Long userId;

    /** Token 名称 */
    @NotBlank(message = "Token 名称不能为空")
    private String tokenName;

    /** 过期时间，为空表示永不过期 */
    private Date expireTime;

    /** 勾选的能力子集，必须落在该用户角色能力上限之内；可为空表示不勾选任何能力 */
    private List<CapabilityRef> capabilities;
}
