package com.zjj.mcp.security;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 后台登录 JWT 的配置项，对应配置文件的 mcp.platform.jwt。
 *
 * @author zhoucx 2026/12/05
 */
@Data
@Component
@ConfigurationProperties(prefix = "mcp.platform.jwt")
public class JwtProperties {

    /** 签名密钥，生产环境必须通过环境变量注入 */
    private String secret;

    /** token 有效期（秒） */
    private Long expireSeconds;
}
