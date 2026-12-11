package com.zjj.mcp.security;

import cn.hutool.jwt.JWT;
import cn.hutool.jwt.signers.JWTSignerUtil;
import com.zjj.mcp.common.exception.BusinessException;
import com.zjj.mcp.rbac.constant.RbacConstant;
import com.zjj.mcp.rbac.entity.McpUserEntity;
import com.zjj.mcp.rbac.mapper.McpUserMapper;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * {@link JwtTokenService} 校验逻辑单元测试。
 *
 * <p>这是登录鉴权的安全底线：alg:none 伪造、错误密钥签名、禁用用户旧 token
 * 都必须被拒，正常启用的用户必须放行。</p>
 *
 * @author zhoucx 2026/12/05
 */
class JwtTokenServiceTest {

    private static final String SECRET = "unit-test-secret";

    private final McpUserMapper userMapper = mock(McpUserMapper.class);

    private final JwtTokenService service = new JwtTokenService(jwtProperties(3600L), userMapper);

    /**
     * 启用用户的 token 往返：生成后能解析出同一身份。
     */
    @Test
    void roundTripForEnabledUser() {
        when(userMapper.selectById(1L)).thenReturn(enabledUser(1L));

        String token = service.createToken(new LoginUser(1L, "admin", "管理员"));

        LoginUser parsed = service.parseToken(token);
        assertEquals(1L, parsed.getUserId());
        assertEquals("admin", parsed.getUsername());
    }

    /**
     * header 里声明 alg:none、签名为空的伪造 token 必须被拒。
     */
    @Test
    void rejectAlgNoneForgery() {
        String noneToken = unsignedToken(1L, "admin");

        assertThrows(BusinessException.class, () -> service.parseToken(noneToken));
    }

    /**
     * 用别的密钥签出来的 token 必须被拒（签名校验不通过）。
     */
    @Test
    void rejectTokenSignedWithWrongKey() {
        String forged = JWT.create()
                .setPayload("userId", 1L)
                .setPayload("username", "admin")
                .setPayload("expireAt", System.currentTimeMillis() + 60000)
                .setSigner(JWTSignerUtil.hs256("another-secret".getBytes(StandardCharsets.UTF_8)))
                .sign();

        assertThrows(BusinessException.class, () -> service.parseToken(forged));
    }

    /**
     * 用户被禁用后，其旧 token 必须立即失效。
     */
    @Test
    void rejectDisabledUser() {
        McpUserEntity user = new McpUserEntity();
        user.setId(2L);
        user.setUsername("disabled");
        user.setIsEnabled(RbacConstant.FLAG_NO);
        when(userMapper.selectById(2L)).thenReturn(user);

        String token = service.createToken(new LoginUser(2L, "disabled", "停用"));

        assertThrows(BusinessException.class, () -> service.parseToken(token));
    }

    /**
     * 用户被删除后，其旧 token 必须失效。
     */
    @Test
    void rejectMissingUser() {
        when(userMapper.selectById(99L)).thenReturn(null);

        String token = service.createToken(new LoginUser(99L, "ghost", "无"));

        assertThrows(BusinessException.class, () -> service.parseToken(token));
    }

    /**
     * 过期 token 必须被拒。
     */
    @Test
    void rejectExpiredToken() {
        JwtTokenService expiredService = new JwtTokenService(jwtProperties(-1L), userMapper);
        when(userMapper.selectById(1L)).thenReturn(enabledUser(1L));

        String token = expiredService.createToken(new LoginUser(1L, "admin", "管理员"));

        assertThrows(BusinessException.class, () -> service.parseToken(token));
    }

    private JwtProperties jwtProperties(Long expireSeconds) {
        JwtProperties properties = new JwtProperties();
        properties.setSecret(SECRET);
        properties.setExpireSeconds(expireSeconds);
        return properties;
    }

    private McpUserEntity enabledUser(Long id) {
        McpUserEntity user = new McpUserEntity();
        user.setId(id);
        user.setUsername("admin");
        user.setDisplayName("管理员");
        user.setIsEnabled(RbacConstant.FLAG_YES);
        return user;
    }

    /**
     * 手工拼一个 header 声明 alg=none、签名为空的 token，模拟攻击者伪造。
     */
    private String unsignedToken(Long userId, String username) {
        String header = base64Url("{\"alg\":\"none\",\"typ\":\"JWT\"}");
        String payload = base64Url("{\"userId\":" + userId + ",\"username\":\"" + username
                + "\",\"expireAt\":" + (System.currentTimeMillis() + 60000) + "}");
        return header + "." + payload + ".";
    }

    private String base64Url(String value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }
}
