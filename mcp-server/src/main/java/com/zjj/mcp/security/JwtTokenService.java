package com.zjj.mcp.security;

import cn.hutool.core.convert.Convert;
import cn.hutool.jwt.JWT;
import cn.hutool.jwt.JWTHeader;
import cn.hutool.jwt.JWTUtil;
import cn.hutool.jwt.signers.JWTSignerUtil;
import com.zjj.mcp.common.apires.CommonErrorCode;
import com.zjj.mcp.common.exception.BusinessException;
import com.zjj.mcp.rbac.constant.RbacConstant;
import com.zjj.mcp.rbac.entity.McpUserEntity;
import com.zjj.mcp.rbac.mapper.McpUserMapper;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * 后台登录 token 的生成与解析。
 *
 * @author zhoucx 2026/12/05
 */
@Component
public class JwtTokenService {

    /** payload 中存放过期时间（毫秒时间戳）的字段名 */
    private static final String CLAIM_EXPIRE_AT = "expireAt";

    /** 只接受 HS256，防止 alg:none / 算法混淆伪造 token */
    private static final String ALLOWED_ALGORITHM = "HS256";

    private final JwtProperties jwtProperties;

    private final McpUserMapper userMapper;

    public JwtTokenService(JwtProperties jwtProperties, McpUserMapper userMapper) {
        this.jwtProperties = jwtProperties;
        this.userMapper = userMapper;
    }

    /**
     * 为登录用户生成 token。
     *
     * @param loginUser 登录用户
     * @return 签名后的 token 字符串
     */
    public String createToken(LoginUser loginUser) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("userId", loginUser.getUserId());
        payload.put("username", loginUser.getUsername());
        payload.put(CLAIM_EXPIRE_AT, System.currentTimeMillis() + jwtProperties.getExpireSeconds() * 1000);
        return JWTUtil.createToken(payload, secretBytes());
    }

    /**
     * 解析并校验 token。
     *
     * @param token 待解析的 token
     * @return 登录用户信息
     * @throws BusinessException token 非法、已过期或用户已禁用时抛出
     */
    public LoginUser parseToken(String token) {
        JWT jwt;
        try {
            // 1、只接受 HS256：显式指定签名器，忽略 token 头里自带的算法，堵住 alg:none 伪造。
            jwt = JWTUtil.parseToken(token);
            if (!ALLOWED_ALGORITHM.equals(Convert.toStr(jwt.getHeader(JWTHeader.ALGORITHM)))) {
                throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
            }
            jwt.setSigner(JWTSignerUtil.hs256(secretBytes()));
            if (!jwt.verify()) {
                throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
            }
        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
        }

        // 2、校验有效期，过期则要求重新登录
        Long expireAt = Convert.toLong(jwt.getPayload(CLAIM_EXPIRE_AT));
        if (expireAt == null || expireAt < System.currentTimeMillis()) {
            throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
        }

        // 3、取出身份信息
        Long userId = Convert.toLong(jwt.getPayload("userId"));
        String username = Convert.toStr(jwt.getPayload("username"));
        if (userId == null || username == null) {
            throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
        }

        // 4、用户必须存在且处于启用状态，禁用用户后其旧 token 立即失效
        McpUserEntity user = userMapper.selectById(userId);
        if (user == null || !RbacConstant.FLAG_YES.equals(user.getIsEnabled())) {
            throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
        }
        return new LoginUser(userId, username, user.getDisplayName());
    }

    /**
     * 获取用于签名的密钥字节。
     *
     * @return 密钥字节
     */
    private byte[] secretBytes() {
        return jwtProperties.getSecret().getBytes(StandardCharsets.UTF_8);
    }
}
