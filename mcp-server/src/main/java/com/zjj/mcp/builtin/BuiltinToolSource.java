package com.zjj.mcp.builtin;

/**
 * 内置工具来源标记接口：实现类的 public 方法挂 Spring AI {@code @Tool} / {@code @ToolParam} 注解即可声明工具，
 * 一个类可以放多个工具，入参 schema 由框架自动生成，不必手写 JSON。
 *
 * <p>{@link BuiltinToolRegistry} 启动时收集容器里所有实现类，反射 {@code @Tool} 方法逐个适配成
 * {@link BuiltinToolHandler}，与直接实现 {@link BuiltinToolHandler} 的老式工具汇入同一张映射表，
 * 后续入库、鉴权、限流、审计全无差别。后台展示名由 {@link BuiltinToolConstant} 登记表提供。</p>
 *
 * @author zhoucx 2026/12/05
 */
public interface BuiltinToolSource {
}
