package com.zjj.mcp.mcp;

import cn.hutool.crypto.SecureUtil;
import com.zjj.mcp.rbac.constant.RbacConstant;
import com.zjj.mcp.rbac.entity.McpUserEntity;
import com.zjj.mcp.rbac.mapper.McpUserMapper;
import com.zjj.mcp.token.entity.McpUserTokenEntity;
import com.zjj.mcp.token.mapper.McpUserTokenMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Date;

/**
 * MCP 请求 Token 校验器。
 *
 * <p>库内只存明文哈希，这里把请求带来的明文哈希后查库，再校验可用与过期。</p>
 *
 * @author zhoucx 2026/12/05
 */
@Component
public class McpTokenValidator {

    @Autowired
    private McpUserTokenMapper userTokenMapper;

    @Autowired
    private McpUserMapper userMapper;

    /**
     * 按明文 Token 查出有效实体。
     *
     * @param rawToken 请求里的 Token 明文，可为 null
     * @return 有效 Token 实体；为空、不存在、已停用、已过期或所属用户已禁用时返回 null
     */
    public McpUserTokenEntity resolve(String rawToken) {
        // 1、明文为空直接判无效。
        if (rawToken == null || rawToken.trim().isEmpty()) {
            return null;
        }

        // 2、按 sha256 哈希查库。
        McpUserTokenEntity token = userTokenMapper.selectByTokenHash(SecureUtil.sha256(rawToken.trim()));
        if (token == null) {
            return null;
        }

        // 3、校验可用状态。
        if (!RbacConstant.FLAG_YES.equals(token.getIsActive())) {
            return null;
        }

        // 4、校验过期时间，为空表示永不过期。
        if (token.getExpireTime() != null && token.getExpireTime().before(new Date())) {
            return null;
        }

        // 5、所属用户必须启用，禁用用户后其 Token 立即失效。
        McpUserEntity user = userMapper.selectById(token.getUserId());
        if (user == null || !RbacConstant.FLAG_YES.equals(user.getIsEnabled())) {
            return null;
        }
        return token;
    }
}
