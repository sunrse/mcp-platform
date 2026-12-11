package com.zjj.mcp.capability.service;

import com.zjj.mcp.token.entity.McpUserTokenEntity;

import java.util.Set;

/**
 * 运行时能力可见性判定。
 *
 * <p>MCP 面的全部列表过滤与调用鉴权都只走这里，保证算可见性的逻辑只有一处。</p>
 *
 * @author zhoucx 2026/12/05
 */
public interface CapabilityVisibilityService {

    /**
     * 计算某个 Token 在某类型下可见的能力编码集合。
     *
     * <p>可见能力 = 已发布 ∩ (该用户所有角色的能力上限) ∩ 该 Token 勾选的能力子集。</p>
     *
     * @param capabilityType 能力类型：TOOL/PROMPT/RESOURCE/SKILL
     * @param token          已通过校验的 Token 实体
     * @return 可见的能力编码集合
     */
    Set<String> visibleCodes(String capabilityType, McpUserTokenEntity token);

    /**
     * 判断某个能力对某个 Token 是否可见。
     *
     * @param capabilityType 能力类型
     * @param capabilityCode 能力编码
     * @param token          已通过校验的 Token 实体
     * @return true 表示可见（可以列出与调用）
     */
    boolean isVisible(String capabilityType, String capabilityCode, McpUserTokenEntity token);
}
