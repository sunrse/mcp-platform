package com.zjj.mcp.token.pojo.vo;

import lombok.Data;

/**
 * 创建 MCP Token 的响应，明文只在这次返回。
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class TokenCreateRes {

    /** Token 明文的完整内容，仅在创建时返回一次，请立即保存 */
    private String tokenPlainText;

    /** Token 的展示信息 */
    private TokenRes token;

    /** 可直接粘贴到 Cursor mcp.json 的配置（仅用户自助创建时生成，含本次明文） */
    private String cursorConfig;
}
