package com.zjj.mcp.token.entity;

import lombok.Data;

import java.util.Date;

/**
 * MCP 访问 Token 实体，对应 mcp_user_token 表。
 *
 * <p>数据库只保存 Token 明文的 sha256 哈希，明文仅在创建时返回一次。</p>
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class McpUserTokenEntity {

    private Long id;
    private Long userId;
    /** Token 名称，便于用户识别用途 */
    private String tokenName;
    /** Token 明文的 sha256 十六进制值 */
    private String tokenHash;
    /** Token 前 8 位，仅用于界面展示 */
    private String tokenPrefix;
    /** 过期时间，为空表示永不过期 */
    private Date expireTime;
    /** 是否可用：1 可用，0 已停用 */
    private Integer isActive;
    private Date createTime;
    private Date updateTime;
}
