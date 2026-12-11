package com.zjj.mcp.builtin;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zjj.mcp.common.apires.CommonErrorCode;
import com.zjj.mcp.common.exception.BusinessException;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 内置工具注册中心。
 *
 * <p>Spring 启动时把容器里所有 {@link BuiltinToolHandler}（老式写法）与 {@link BuiltinToolSource}
 * （{@code @Tool} 注解写法）汇总成一张「工具编码 → 处理器」映射表。这张表就是内置工具的事实源：
 * 启动同步入库、MCP 注册以及运行时调用都从这里取。</p>
 *
 * @author zhoucx 2026/12/05
 */
@Component
public class BuiltinToolRegistry {

    private final Map<String, BuiltinToolHandler> handlerMap = new LinkedHashMap<String, BuiltinToolHandler>();

    /**
     * 构造注册中心，收集全部内置工具。
     *
     * <p>老式处理器用 {@link ObjectProvider} 收：允许一个都没有（当前内置工具全走 {@code @Tool} 注解），
     * 否则容器里没有 {@link BuiltinToolHandler} 实现时，注入 {@code List} 会直接启动失败。</p>
     *
     * @param handlerProvider 直接实现 {@link BuiltinToolHandler} 的内置工具，可为空
     * @param sourceList      {@code @Tool} 注解声明的内置工具来源
     * @param objectMapper    MCP 服务端专用 ObjectMapper
     */
    @Autowired
    public BuiltinToolRegistry(ObjectProvider<BuiltinToolHandler> handlerProvider,
            List<BuiltinToolSource> sourceList,
            @Qualifier("mcpServerObjectMapper") ObjectMapper objectMapper) {
        // 1、老式工具直接入库。
        handlerProvider.forEach(handler -> handlerMap.put(handler.capabilityCode(), handler));

        // 2、注解来源反射成 ToolCallback，逐个适配后合入同一张表。
        for (BuiltinToolSource source : sourceList) {
            ToolCallback[] callbacks = MethodToolCallbackProvider.builder()
                    .toolObjects(source)
                    .build()
                    .getToolCallbacks();
            for (ToolCallback callback : callbacks) {
                String capabilityCode = callback.getToolDefinition().name();
                handlerMap.put(capabilityCode,
                        new AnnotatedToolHandler(callback, BuiltinToolConstant.displayNameOf(capabilityCode), objectMapper));
            }
        }
    }

    /**
     * 查询全部内置工具。
     *
     * @return 内置工具处理器列表
     */
    public List<BuiltinToolHandler> all() {
        return new ArrayList<BuiltinToolHandler>(handlerMap.values());
    }

    /**
     * 按工具编码查询处理器。
     *
     * @param capabilityCode 工具编码
     * @return 处理器，不存在时返回 null
     */
    public BuiltinToolHandler get(String capabilityCode) {
        return handlerMap.get(capabilityCode);
    }

    /**
     * 执行内置工具。
     *
     * @param capabilityCode 工具编码
     * @param args           工具入参
     * @return 执行结果
     */
    public Object execute(String capabilityCode, Map<String, Object> args) {
        BuiltinToolHandler handler = handlerMap.get(capabilityCode);
        if (handler == null) {
            throw new BusinessException(CommonErrorCode.NOT_FOUND.getCode(), "内置工具不存在：" + capabilityCode);
        }
        return handler.execute(args);
    }
}
