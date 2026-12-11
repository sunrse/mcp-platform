package com.zjj.mcp.me.controller;

import com.zjj.mcp.capability.pojo.vo.CapabilityRes;
import com.zjj.mcp.common.apires.ApiResponse;
import com.zjj.mcp.common.apires.CommonErrorCode;
import com.zjj.mcp.common.exception.BusinessException;
import com.zjj.mcp.me.pojo.MeTokenCreateReq;
import com.zjj.mcp.security.LoginUserContext;
import com.zjj.mcp.token.pojo.dto.TokenCreateReq;
import com.zjj.mcp.token.pojo.vo.TokenCreateRes;
import com.zjj.mcp.token.pojo.vo.TokenRes;
import com.zjj.mcp.token.service.TokenService;
import jakarta.validation.Valid;
import org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerStreamableHttpProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

/**
 * 用户自助的 MCP 配置接口：管理自己的 Token 并生成 Cursor 接入配置。
 *
 * <p>只要求登录、不需要后台权限点，所有操作都限定在当前登录人名下。</p>
 *
 * @author zhoucx 2026/12/05
 */
@RestController
@RequestMapping("/api/me")
public class MeController {

    @Autowired
    private TokenService tokenService;

    @Autowired
    private McpServerStreamableHttpProperties streamableHttpProperties;

    /**
     * 当前登录人可用的候选能力（角色能力上限），用于勾选 Token 能力子集。
     *
     * @return 候选能力列表
     */
    @GetMapping("/capabilities")
    public ApiResponse<List<CapabilityRes>> myCapabilities() {
        return ApiResponse.success(tokenService.candidateCapabilities(currentUserId()));
    }

    /**
     * 当前登录人的 Token 列表。
     *
     * @return Token 列表
     */
    @GetMapping("/tokens")
    public ApiResponse<List<TokenRes>> myTokens() {
        return ApiResponse.success(tokenService.listTokens(currentUserId()));
    }

    /**
     * 为当前登录人创建 Token，返回明文与可直接使用的 Cursor mcp.json。
     *
     * @param req 创建请求
     * @return 含明文、Token 信息与 Cursor 配置的响应
     */
    @PostMapping("/tokens")
    public ApiResponse<TokenCreateRes> createMyToken(@Valid @RequestBody MeTokenCreateReq req) {
        TokenCreateReq createReq = new TokenCreateReq();
        createReq.setUserId(currentUserId());
        createReq.setTokenName(req.getTokenName());
        createReq.setExpireTime(req.getExpireTime());
        createReq.setCapabilities(req.getCapabilities());

        TokenCreateRes res = tokenService.createToken(createReq);
        res.setCursorConfig(buildCursorConfig(res.getTokenPlainText()));
        return ApiResponse.success(res);
    }

    /**
     * 启用或停用当前登录人的某个 Token。
     *
     * @param id       Token ID
     * @param isActive 是否可用：1 可用，0 停用
     * @return 空成功响应
     */
    @PutMapping("/tokens/{id}/active")
    public ApiResponse<Void> updateMyTokenActive(@PathVariable Long id, @RequestParam Integer isActive) {
        tokenService.requireOwner(id, currentUserId());
        tokenService.updateTokenActive(id, isActive);
        return ApiResponse.success();
    }

    /**
     * 删除当前登录人的某个 Token。
     *
     * @param id Token ID
     * @return 空成功响应
     */
    @DeleteMapping("/tokens/{id}")
    public ApiResponse<Void> deleteMyToken(@PathVariable Long id) {
        tokenService.requireOwner(id, currentUserId());
        tokenService.deleteToken(id);
        return ApiResponse.success();
    }

    /**
     * 取当前登录人ID，未登录直接 401。
     *
     * @return 当前登录人ID
     */
    private Long currentUserId() {
        Long userId = LoginUserContext.currentUserId();
        if (userId == null) {
            throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
        }
        return userId;
    }

    /**
     * 生成 Cursor 的 mcp.json 片段。Token 明文由服务端生成的十六进制串、base 来自请求，均无需转义。
     *
     * @param tokenPlainText Token 明文
     * @return mcp.json 文本
     */
    private String buildCursorConfig(String tokenPlainText) {
        String base = ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString();
        String url = base + streamableHttpProperties.getMcpEndpoint();
        return "{\n"
                + "  \"mcpServers\": {\n"
                + "    \"mcp-platform\": {\n"
                + "      \"url\": \"" + url + "\",\n"
                + "      \"headers\": { \"Authorization\": \"Bearer " + tokenPlainText + "\" }\n"
                + "    }\n"
                + "  }\n"
                + "}";
    }
}
