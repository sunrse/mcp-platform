package com.zjj.mcp.ratelimit;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 限流配置项，对应配置文件的 mcp.platform.rate-limit。
 *
 * @author zhoucx 2026/12/05
 */
@Data
@Component
@ConfigurationProperties(prefix = "mcp.platform.rate-limit")
public class RateLimitProperties {

    /** 能力未单独配置限流（rate_limit_per_minute 为空）时，每 Token 每分钟的调用上限 */
    private int defaultPerMinute = 60;

    /** 能力级总限流：单个能力每分钟所有 Token 合计的调用上限，防单能力被打爆 */
    private int toolDefaultPerMinute = 600;
}
