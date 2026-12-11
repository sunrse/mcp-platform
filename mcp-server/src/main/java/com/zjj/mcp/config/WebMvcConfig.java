package com.zjj.mcp.config;

import com.zjj.mcp.security.AdminAuthInterceptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Arrays;

/**
 * Web MVC 配置：把后台鉴权拦截器挂到 /api/** 上，并按配置放行跨域。
 *
 * @author zhoucx 2026/12/05
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @Autowired
    private AdminAuthInterceptor adminAuthInterceptor;

    /** 允许跨域的前端源，逗号分隔；为空表示不放行任何跨域 */
    @Value("${mcp.platform.cors.allowed-origins:}")
    private String allowedOrigins;

    /**
     * 注册拦截器：所有 /api/** 接口都要登录，登录接口与健康检查除外。
     *
     * @param registry 拦截器注册器
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(adminAuthInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns("/api/auth/login", "/api/health");
    }

    /**
     * 配置 /api/** 的跨域：只放行配置里显式声明的源，不能用 {@code *} 配合携带凭证。
     *
     * <p>跨域预检（OPTIONS）由 Spring MVC 在进入拦截器前处理，不会被登录校验拦下。</p>
     *
     * @param registry 跨域注册器
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        if (allowedOrigins == null || allowedOrigins.trim().isEmpty()) {
            return;
        }
        String[] origins = Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .toArray(String[]::new);
        if (origins.length == 0) {
            return;
        }
        registry.addMapping("/api/**")
                .allowedOrigins(origins)
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true)
                .maxAge(3600);
    }
}
