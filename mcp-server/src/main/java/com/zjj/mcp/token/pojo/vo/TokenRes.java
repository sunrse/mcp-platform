package com.zjj.mcp.token.pojo.vo;

import com.zjj.mcp.capability.pojo.CapabilityRef;
import lombok.Data;

import java.util.Date;
import java.util.List;

/**
 * MCP Token 展示信息（不含明文）。
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class TokenRes {

    private Long id;
    private Long userId;
    private String tokenName;
    /** Token 前 8 位，仅用于展示 */
    private String tokenPrefix;
    private Date expireTime;
    private Integer isActive;
    private Date createTime;
    /** 该 Token 勾选的能力子集 */
    private List<CapabilityRef> capabilities;
}
