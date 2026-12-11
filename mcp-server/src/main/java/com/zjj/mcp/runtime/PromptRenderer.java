package com.zjj.mcp.runtime;

import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Prompt 模板渲染器。
 *
 * <p>纯字符串替换：把模板里的 <code>${参数名}</code> 换成调用方传入的参数值，不执行任何代码。</p>
 *
 * @author zhoucx 2026/12/05
 */
@Component
public class PromptRenderer {

    /**
     * 渲染模板。
     *
     * @param template  模板文本
     * @param arguments 参数，可为 null
     * @return 渲染后的文本
     */
    public String render(String template, Map<String, Object> arguments) {
        if (template == null) {
            return "";
        }
        String result = template;
        if (arguments != null) {
            for (Map.Entry<String, Object> entry : arguments.entrySet()) {
                // shortcut: 不校验必填参数，未传的参数占位符原样保留；若需严格校验再按 argumentsSchema 补。
                String value = entry.getValue() == null ? "" : String.valueOf(entry.getValue());
                result = result.replace("${" + entry.getKey() + "}", value);
            }
        }
        return result;
    }
}
