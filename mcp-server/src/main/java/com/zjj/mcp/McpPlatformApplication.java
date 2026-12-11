package com.zjj.mcp;

import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * MCP 能力平台启动类。
 *
 * <p>本项目把后台管理（/api）与 MCP 服务（/mcp）放在同一个 Spring Boot 进程里，
 * 两边共用同一套 RBAC 与能力注册中心。</p>
 *
 * @author zhoucx 2026/12/05
 */
@MapperScan(basePackages = "com.zjj.mcp", annotationClass = Mapper.class)
@SpringBootApplication
public class McpPlatformApplication {

    /**
     * 启动后端服务。
     *
     * @param args 命令行启动参数
     */
    public static void main(String[] args) {
        SpringApplication.run(McpPlatformApplication.class, args);
    }

}
