package com.zjj.mcp.ratelimit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

/**
 * 限流服务：Redis 固定窗口计数，多实例共用同一份计数，不使用单机内存。
 *
 * <p>key 规划见设计 §9.2：每 Token 每能力一个窗口，能力再加一道总窗口防单能力被打爆。
 * 计数与判断放在同一段 Lua 里执行，保证原子性。</p>
 *
 * @author zhoucx 2026/12/05
 */
@Component
public class RateLimitService {

    private static final Logger logger = LoggerFactory.getLogger(RateLimitService.class);

    /** 固定窗口长度（秒） */
    private static final String WINDOW_SECONDS = "60";

    private static final String TOKEN_KEY_PREFIX = "mcp:rl:token:";
    private static final String TOOL_KEY_PREFIX = "mcp:rl:tool:";

    /**
     * 固定窗口脚本：先自增并判断该 Token 的窗口，只有它没超限才自增能力级总窗口；
     * 任一窗口超限返回 0（拒绝），否则返回 1（放行）。
     *
     * <p>顺序很关键：被 Token 级限制拒绝的请求不再计入能力级总窗口，
     * 否则单个坏 Token 狂刷就能把整个能力的公共额度打满，连带拖垮其它正常 Token。</p>
     */
    private static final RedisScript<Long> FIXED_WINDOW_SCRIPT = new DefaultRedisScript<Long>(
            "local tokenCount = redis.call('incr', KEYS[1])\n"
                    + "if tonumber(tokenCount) == 1 then redis.call('expire', KEYS[1], ARGV[1]) end\n"
                    + "if tonumber(tokenCount) > tonumber(ARGV[2]) then return 0 end\n"
                    + "local toolCount = redis.call('incr', KEYS[2])\n"
                    + "if tonumber(toolCount) == 1 then redis.call('expire', KEYS[2], ARGV[1]) end\n"
                    + "if tonumber(toolCount) > tonumber(ARGV[3]) then return 0\n"
                    + "end\n"
                    + "return 1", Long.class);

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private RateLimitProperties rateLimitProperties;

    /**
     * 申请一次调用额度。
     *
     * @param capabilityCode     能力编码
     * @param tokenId            调用方 Token ID
     * @param limitPerMinute     能力单独配置的每 Token 每分钟上限，为空则用平台默认值
     * @return true 表示放行，false 表示已超限
     */
    public boolean tryAcquire(String capabilityCode, Long tokenId, Integer limitPerMinute) {
        // 1、确定该 Token 的每分钟上限：能力配置优先，否则用平台默认值。
        int tokenLimit = limitPerMinute == null || limitPerMinute <= 0
                ? rateLimitProperties.getDefaultPerMinute() : limitPerMinute;

        // 2、两个窗口一起自增与判断，任一超限即拒绝。
        List<String> keys = Arrays.asList(TOKEN_KEY_PREFIX + tokenId + ":" + capabilityCode,
                TOOL_KEY_PREFIX + capabilityCode);
        try {
            Long allowed = stringRedisTemplate.execute(FIXED_WINDOW_SCRIPT, keys, WINDOW_SECONDS,
                    String.valueOf(tokenLimit), String.valueOf(rateLimitProperties.getToolDefaultPerMinute()));
            // 脚本没返回结果（理论上不该发生）按拒绝处理，避免限流被绕过。
            return allowed != null && allowed > 0;
        } catch (Exception exception) {
            // shortcut: Redis 故障时放行（可用性优先）；若要强一致限流，改为返回 false 并告警。
            logger.warn("限流校验失败，本次放行：capability={}，原因={}", capabilityCode, exception.getMessage());
            return true;
        }
    }
}
