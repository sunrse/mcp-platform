package com.zjj.mcp.token.entity;

import lombok.Data;

import java.util.Date;

/**
 * Token 可用能力子集实体，对应 mcp_token_capability 表。
 *
 * <p>Token 能用哪些能力 = 用户角色能力上限与这里的子集的交集。</p>
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class McpTokenCapabilityEntity {

    private Long id;
    private Long tokenId;
    private String capabilityType;
    private String capabilityCode;
    private Date createTime;
}
