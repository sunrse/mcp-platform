package com.zjj.mcp.token.service;

import com.zjj.mcp.capability.pojo.vo.CapabilityRes;
import com.zjj.mcp.token.pojo.dto.TokenCreateReq;
import com.zjj.mcp.token.pojo.vo.TokenCreateRes;
import com.zjj.mcp.token.pojo.vo.TokenRes;

import java.util.List;

/**
 * MCP Token 管理业务接口。
 *
 * @author zhoucx 2026/12/05
 */
public interface TokenService {

    /**
     * 查询 Token 列表。
     *
     * @param userId 所属用户ID，为 null 表示查全部
     * @return Token 列表
     */
    List<TokenRes> listTokens(Long userId);

    /**
     * 创建 Token，明文只在返回里出现一次。
     *
     * @param req 创建请求
     * @return 含明文与展示信息的响应
     */
    TokenCreateRes createToken(TokenCreateReq req);

    /**
     * 启用或停用 Token。
     *
     * @param id       Token ID
     * @param isActive 是否可用：1 可用，0 停用
     */
    void updateTokenActive(Long id, Integer isActive);

    /**
     * 删除 Token 及其能力勾选。
     *
     * @param id Token ID
     */
    void deleteToken(Long id);

    /**
     * 查询某用户的候选能力（= 该用户角色能力上限），用于创建 Token 时勾选。
     *
     * @param userId 用户ID
     * @return 候选能力列表
     */
    List<CapabilityRes> candidateCapabilities(Long userId);

    /**
     * 清理某用户下的全部 Token 及其能力勾选（删除用户时调用）。
     *
     * @param userId 用户ID
     */
    void deleteTokensByUser(Long userId);

    /**
     * 校验 Token 归属：不属于该用户时抛 403（用户自助操作自己的 Token 时用）。
     *
     * @param id     Token ID
     * @param userId 期望的归属用户ID
     */
    void requireOwner(Long id, Long userId);
}
