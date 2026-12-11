package com.zjj.mcp.token.controller;

import com.zjj.mcp.capability.pojo.vo.CapabilityRes;
import com.zjj.mcp.common.apires.ApiResponse;
import com.zjj.mcp.token.pojo.dto.TokenCreateReq;
import com.zjj.mcp.token.pojo.vo.TokenCreateRes;
import com.zjj.mcp.token.pojo.vo.TokenRes;
import com.zjj.mcp.token.service.TokenService;
import jakarta.validation.Valid;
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

import java.util.List;

/**
 * 后台 MCP Token 管理接口。
 *
 * @author zhoucx 2026/12/05
 */
@RestController
@RequestMapping("/api/tokens")
public class TokenController {

    @Autowired
    private TokenService tokenService;

    /**
     * 查询 Token 列表。
     *
     * @param userId 所属用户ID，可为空表示查全部
     * @return Token 列表
     */
    @GetMapping
    public ApiResponse<List<TokenRes>> listTokens(@RequestParam(required = false) Long userId) {
        return ApiResponse.success(tokenService.listTokens(userId));
    }

    /**
     * 查询某用户的候选能力（角色能力上限），用于创建 Token 时勾选。
     *
     * @param userId 用户ID
     * @return 候选能力列表
     */
    @GetMapping("/candidates")
    public ApiResponse<List<CapabilityRes>> candidateCapabilities(@RequestParam Long userId) {
        return ApiResponse.success(tokenService.candidateCapabilities(userId));
    }

    /**
     * 创建 Token，明文只在本次响应里返回一次。
     *
     * @param req 创建请求
     * @return 含明文与展示信息的响应
     */
    @PostMapping
    public ApiResponse<TokenCreateRes> createToken(@Valid @RequestBody TokenCreateReq req) {
        return ApiResponse.success(tokenService.createToken(req));
    }

    /**
     * 启用或停用 Token。
     *
     * @param id       Token ID
     * @param isActive 是否可用：1 可用，0 停用
     * @return 空成功响应
     */
    @PutMapping("/{id}/active")
    public ApiResponse<Void> updateTokenActive(@PathVariable Long id, @RequestParam Integer isActive) {
        tokenService.updateTokenActive(id, isActive);
        return ApiResponse.success();
    }

    /**
     * 删除 Token。
     *
     * @param id Token ID
     * @return 空成功响应
     */
    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteToken(@PathVariable Long id) {
        tokenService.deleteToken(id);
        return ApiResponse.success();
    }
}
