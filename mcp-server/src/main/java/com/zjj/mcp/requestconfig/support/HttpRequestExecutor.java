package com.zjj.mcp.requestconfig.support;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zjj.mcp.common.apires.CommonErrorCode;
import com.zjj.mcp.common.exception.BusinessException;
import com.zjj.mcp.datasource.support.DataSourcePasswordCodec;
import com.zjj.mcp.requestconfig.entity.McpRequestConfigEntity;
import okhttp3.Call;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * HTTP 请求配置执行器。
 *
 * <p>后台「试调」与 DSL 的 http 步骤都复用这里：按配置里的 url/请求头/请求体模板发起真实请求，
 * 把响应体解析成结构化结果，便于 DSL 后续用 {@code ${stepId.data.xxx}} 取字段。</p>
 *
 * @author zhoucx 2026/12/05
 */
@Component
public class HttpRequestExecutor {

    /** 模板里的 ${参数名} 占位符 */
    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\$\\{([^}]+)}");

    private static final MediaType JSON_MEDIA_TYPE = MediaType.parse("application/json; charset=utf-8");

    private static final int DEFAULT_CONNECT_TIMEOUT_MS = 3000;
    private static final int DEFAULT_READ_TIMEOUT_MS = 5000;

    private static final int MAX_BODY_LENGTH = 8000;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DataSourcePasswordCodec passwordCodec;

    // 不跟随重定向：出站只在发起前对初始 url 做一次 SSRF 校验，跟随 302 会绕过校验打到内网。
    private final OkHttpClient httpClient = new OkHttpClient.Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build();

    /**
     * 按配置执行一次 HTTP 请求。
     *
     * @param config    请求配置
     * @param params    本次运行参数，会覆盖配置里的默认参数
     * @param timeoutMs 单次请求读取超时覆盖值（毫秒），为空或不大于 0 时用配置的读取超时
     * @return 结构化结果：{@code status}（状态码）、{@code data}（解析后的响应体）、{@code body}（响应体原文）
     */
    public Map<String, Object> execute(McpRequestConfigEntity config, Map<String, Object> params, Integer timeoutMs) {
        // 1、合并默认参数与本次运行参数。
        Map<String, Object> finalParams = mergeParams(parseObjectMap(config.getParamsDefault()), params);

        // 2、按参数替换 url 与请求体模板，组好请求头；出站前先做 SSRF 校验。
        String url = replacePlaceholder(config.getUrl(), finalParams);
        OutboundUrlGuard.check(url);
        String bodyTemplate = replacePlaceholder(config.getBodyTemplate(), finalParams);
        Map<String, String> headerMap = parseStringMap(decryptHeaders(config.getHeaders()));

        // 3、发起请求并解析响应。
        try {
            Response response = sendRequest(config, timeoutMs, url, bodyTemplate, headerMap);
            try {
                ResponseBody responseBody = response.body();
                String rawBody = responseBody == null ? "" : responseBody.string().trim();
                Map<String, Object> result = new LinkedHashMap<String, Object>();
                result.put("status", response.code());
                result.put("data", parseBody(rawBody));
                // shortcut: 响应体原文截断到 8000 字符，防止超大响应塞爆工具返回；需要完整原文时再改为按需截断。
                result.put("body", truncate(rawBody));
                return result;
            } finally {
                response.close();
            }
        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BusinessException(CommonErrorCode.SYSTEM_ERROR.getCode(), "HTTP 请求失败：" + exception.getMessage());
        }
    }

    /**
     * 构建客户端并发起请求。
     *
     * @param config       请求配置
     * @param timeoutMs    读取超时覆盖值（毫秒），可为空
     * @param url          替换后的请求地址
     * @param bodyTemplate 替换后的请求体
     * @param headerMap    请求头
     * @return OkHttp 响应
     * @throws Exception 请求异常
     */
    private Response sendRequest(McpRequestConfigEntity config, Integer timeoutMs, String url,
                                 String bodyTemplate, Map<String, String> headerMap) throws Exception {
        // 1、超时：连接用配置值，读取在配置值与覆盖值之间取较小者。
        int connectTimeoutMs = defaultInteger(config.getConnectTimeoutMs(), DEFAULT_CONNECT_TIMEOUT_MS);
        int readTimeoutMs = defaultInteger(config.getReadTimeoutMs(), DEFAULT_READ_TIMEOUT_MS);
        if (timeoutMs != null && timeoutMs > 0) {
            readTimeoutMs = Math.min(readTimeoutMs, timeoutMs);
        }

        // 2、组装请求：请求头逐个写入，非 GET/HEAD 才带请求体。
        String method = config.getMethod() == null ? "GET" : config.getMethod().trim().toUpperCase();
        Request.Builder requestBuilder = new Request.Builder().url(url);
        for (Map.Entry<String, String> entry : headerMap.entrySet()) {
            requestBuilder.header(entry.getKey(), entry.getValue());
        }
        RequestBody requestBody = null;
        if (!"GET".equals(method) && !"HEAD".equals(method)) {
            requestBody = RequestBody.create(bodyTemplate == null ? "{}" : bodyTemplate, JSON_MEDIA_TYPE);
            if (!hasContentType(headerMap)) {
                requestBuilder.header("Content-Type", "application/json; charset=UTF-8");
            }
        }

        // 3、复用同一个 client，仅对本次调用设置整体超时（连接 + 读取），避免每次请求都新建客户端。
        Call call = httpClient.newCall(requestBuilder.method(method, requestBody).build());
        call.timeout().timeout((long) connectTimeoutMs + readTimeoutMs, TimeUnit.MILLISECONDS);
        return call.execute();
    }

    /**
     * 解密请求头：库里存的是 AES 密文；历史明文数据原样使用，用户下次保存会自动加密。
     *
     * @param headers 落库的请求头文本
     * @return 明文请求头，为空时返回 null
     */
    private String decryptHeaders(String headers) {
        if (headers == null || headers.trim().isEmpty()) {
            return null;
        }
        return headers.startsWith("AES:") ? passwordCodec.decrypt(headers) : headers;
    }

    /**
     * 把响应体文本解析成结构化结果，解析不了就原样返回文本。
     *
     * @param rawBody 响应体原文
     * @return 解析后的对象或原始文本
     */
    private Object parseBody(String rawBody) {
        if (rawBody.isEmpty()) {
            return "";
        }
        try {
            return objectMapper.readValue(rawBody, Object.class);
        } catch (Exception exception) {
            return rawBody;
        }
    }

    /**
     * 替换模板里的 ${参数名} 占位符。
     *
     * @param template 模板文本
     * @param params   参数
     * @return 替换后的文本，模板为空时原样返回
     */
    private String replacePlaceholder(String template, Map<String, Object> params) {
        if (template == null) {
            return null;
        }
        Matcher matcher = PLACEHOLDER_PATTERN.matcher(template);
        StringBuffer buffer = new StringBuffer();
        while (matcher.find()) {
            Object value = params.get(matcher.group(1).trim());
            matcher.appendReplacement(buffer, Matcher.quoteReplacement(value == null ? "" : String.valueOf(value)));
        }
        matcher.appendTail(buffer);
        return buffer.toString();
    }

    /**
     * 合并默认参数与运行时参数，运行时参数优先。
     *
     * @param defaultParams 默认参数
     * @param runtimeParams 运行时参数
     * @return 合并后的参数
     */
    private Map<String, Object> mergeParams(Map<String, Object> defaultParams, Map<String, Object> runtimeParams) {
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.putAll(defaultParams);
        if (runtimeParams != null) {
            result.putAll(runtimeParams);
        }
        return result;
    }

    /**
     * 解析 JSON 对象文本。
     *
     * @param json JSON 文本
     * @return Map，文本为空时返回空 Map
     */
    private Map<String, Object> parseObjectMap(String json) {
        if (json == null || json.trim().isEmpty()) {
            return new LinkedHashMap<String, Object>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {
            });
        } catch (Exception exception) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "JSON 对象格式不正确：" + json);
        }
    }

    /**
     * 解析请求头 JSON 为字符串 Map。
     *
     * @param json 请求头 JSON
     * @return 请求头 Map
     */
    private Map<String, String> parseStringMap(String json) {
        Map<String, String> result = new LinkedHashMap<String, String>();
        for (Map.Entry<String, Object> entry : parseObjectMap(json).entrySet()) {
            if (entry.getValue() != null) {
                result.put(entry.getKey(), String.valueOf(entry.getValue()));
            }
        }
        return result;
    }

    /**
     * 判断请求头里是否已经带了 Content-Type。
     *
     * @param headerMap 请求头
     * @return true 表示已带
     */
    private boolean hasContentType(Map<String, String> headerMap) {
        for (String key : headerMap.keySet()) {
            if ("Content-Type".equalsIgnoreCase(key)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 截断过长的响应体。
     *
     * @param text 文本
     * @return 截断后的文本
     */
    private String truncate(String text) {
        if (text.length() <= MAX_BODY_LENGTH) {
            return text;
        }
        return text.substring(0, MAX_BODY_LENGTH) + "...(truncated)";
    }

    /**
     * 取整数默认值。
     *
     * @param value        原始值
     * @param defaultValue 默认值
     * @return 最终值
     */
    private Integer defaultInteger(Integer value, Integer defaultValue) {
        return value == null ? defaultValue : value;
    }
}
