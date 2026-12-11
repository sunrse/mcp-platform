package com.zjj.mcp.runtime;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * JSON DSL 引擎配置项，对应配置文件的 mcp.platform.dsl。
 *
 * @author zhoucx 2026/12/05
 */
@Data
@Component
@ConfigurationProperties(prefix = "mcp.platform.dsl")
public class DslProperties {

    /** 单次工具调用的总超时（毫秒） */
    private int totalTimeoutMs = 10000;

    /** sql 步骤默认返回行数 */
    private int defaultMaxRows = 100;

    /** sql 步骤允许配置的行数上限 */
    private int maxMaxRows = 1000;
}
