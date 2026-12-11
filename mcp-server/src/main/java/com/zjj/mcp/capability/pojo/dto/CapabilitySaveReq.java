package com.zjj.mcp.capability.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 能力新增/修改请求。
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class CapabilitySaveReq {

    /** 能力类型：TOOL/PROMPT/RESOURCE/SKILL，创建后不可改 */
    @NotBlank(message = "能力类型不能为空")
    private String capabilityType;

    /** 能力编码，MCP 客户端看到的名字，创建后不可改 */
    @NotBlank(message = "能力编码不能为空")
    private String capabilityCode;

    /** 能力名称 */
    @NotBlank(message = "能力名称不能为空")
    private String name;

    /** 能力说明，会下发给 MCP 客户端 */
    private String description;

    /** 分类，用于能力广场筛选 */
    private String category;

    /** 能力定义 JSON，按类型不同结构 */
    private String definition;

    /** 可见性：PRIVATE 私有 / PUBLIC 公开，为空按 PRIVATE 处理 */
    private String visibility;

    /** 每分钟调用上限，为空用平台默认值 */
    private Integer rateLimitPerMinute;
}
