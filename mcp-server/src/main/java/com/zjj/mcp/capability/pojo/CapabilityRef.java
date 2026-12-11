package com.zjj.mcp.capability.pojo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 能力引用（类型 + 编码），用于角色能力授权与 Token 能力勾选。
 *
 * @author zhoucx 2026/12/05
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CapabilityRef {

    /** 能力类型：TOOL/PROMPT/RESOURCE/SKILL */
    private String capabilityType;

    /** 能力编码 */
    private String capabilityCode;
}
