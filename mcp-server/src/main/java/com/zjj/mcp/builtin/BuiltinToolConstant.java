package com.zjj.mcp.builtin;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 内置工具登记表：工具编码常量 → 后台展示名。
 *
 * <p>工具编码做成 {@code public static final String} 常量，是为了让工具方法上的
 * {@code @Tool(name = ...)} 能直接引用（注解值必须是编译期常量，枚举做不到）。
 * 加新工具时在这里补一条常量 + 一条 Map 即可，不用再在工具类里单独维护映射。</p>
 *
 * @author zhoucx 2026/12/05
 */
public final class BuiltinToolConstant {

    /** 查询数据源列表 */
    public static final String LIST_DATA_SOURCES = "list_data_sources";

    /** 只读查询数据源 */
    public static final String QUERY_DATA_SOURCE = "query_data_source";

    /** 工具编码 → 后台展示名 */
    private static final Map<String, String> DISPLAY_NAMES;

    static {
        Map<String, String> names = new LinkedHashMap<String, String>();
        names.put(LIST_DATA_SOURCES, "查询数据源列表");
        names.put(QUERY_DATA_SOURCE, "只读查询数据源");
        DISPLAY_NAMES = Collections.unmodifiableMap(names);
    }

    private BuiltinToolConstant() {
    }

    /**
     * 按工具编码取后台展示名，未登记的编码原样返回。
     *
     * @param capabilityCode 工具编码，即 {@code @Tool(name = ...)}
     * @return 展示名
     */
    public static String displayNameOf(String capabilityCode) {
        String displayName = DISPLAY_NAMES.get(capabilityCode);
        return displayName == null ? capabilityCode : displayName;
    }
}
