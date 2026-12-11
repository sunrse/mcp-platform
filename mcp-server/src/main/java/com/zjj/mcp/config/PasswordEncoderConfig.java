package com.zjj.mcp.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 密码加密配置。
 *
 * <p>项目里只有密码一处需要加密，统一用 BCrypt，不引入完整的 Spring Security 过滤器链。</p>
 *
 * @author zhoucx 2026/12/05
 */
@Configuration
public class PasswordEncoderConfig {

    /**
     * 密码加密器，注册为 Bean 供登录校验与用户密码写入复用。
     *
     * @return BCrypt 密码加密器
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
