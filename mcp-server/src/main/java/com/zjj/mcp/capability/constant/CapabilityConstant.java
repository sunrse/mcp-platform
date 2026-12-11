package com.zjj.mcp.capability.constant;

import java.util.List;

/**
 * 能力的类型、来源、生命周期与可见性常量。
 *
 * @author zhoucx 2026/12/05
 */
public final class CapabilityConstant {

    // 1、能力类型
    public static final String TYPE_TOOL = "TOOL";
    public static final String TYPE_PROMPT = "PROMPT";
    public static final String TYPE_RESOURCE = "RESOURCE";
    public static final String TYPE_SKILL = "SKILL";

    /** 全部能力类型 */
    public static final List<String> ALL_TYPES = List.of(TYPE_TOOL, TYPE_PROMPT, TYPE_RESOURCE, TYPE_SKILL);

    // 2、能力来源：内置由代码注册中心同步，不可编辑
    public static final String SOURCE_BUILTIN = "BUILTIN";
    public static final String SOURCE_USER = "USER";

    // 3、生命周期：只有草稿与已下线可以编辑
    public static final String LIFECYCLE_DRAFT = "DRAFT";
    public static final String LIFECYCLE_PUBLISHED = "PUBLISHED";
    public static final String LIFECYCLE_OFFLINE = "OFFLINE";

    // 4、可见性
    public static final String VISIBILITY_PRIVATE = "PRIVATE";
    public static final String VISIBILITY_PUBLIC = "PUBLIC";

    private CapabilityConstant() {
    }
}
