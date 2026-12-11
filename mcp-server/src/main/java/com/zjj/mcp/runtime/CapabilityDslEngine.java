package com.zjj.mcp.runtime;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zjj.mcp.capability.constant.CapabilityConstant;
import com.zjj.mcp.common.apires.CommonErrorCode;
import com.zjj.mcp.common.exception.BusinessException;
import com.zjj.mcp.datasource.mapper.McpDataSourceMapper;
import com.zjj.mcp.datasource.support.ExternalDataSourceSqlExecutor;
import com.zjj.mcp.requestconfig.entity.McpRequestConfigEntity;
import com.zjj.mcp.requestconfig.mapper.McpRequestConfigMapper;
import com.zjj.mcp.requestconfig.support.HttpRequestExecutor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 动态工具的 JSON DSL 执行引擎。
 *
 * <p>固定引擎，无沙箱、无反射：按 {@code steps} 顺序执行 http/sql/template/pick 四类步骤，
 * 步骤输出按 {@code id} 存入上下文，最后把 {@code output} 指向的结果序列化为 JSON 文本。
 * 变量引用 {@code ${input.x}} / {@code ${stepId.x}} 与 SQL 里的 {@code #{expr}} 都只允许引用前序步骤，
 * 且 {@code #{} } 一律走预编译占位，杜绝字符串拼接注入。</p>
 *
 * @author zhoucx 2026/12/05
 */
@Component
public class CapabilityDslEngine {

    /** 支持的 DSL 版本 */
    private static final int SUPPORTED_DSL_VERSION = 1;

    /** 工具入参在变量上下文里的保留名 */
    private static final String VAR_INPUT = "input";

    // 步骤类型
    private static final String STEP_HTTP = "http";
    private static final String STEP_SQL = "sql";
    private static final String STEP_TEMPLATE = "template";
    private static final String STEP_PICK = "pick";

    /** template 步骤输出里的正文字段名 */
    private static final String FIELD_TEXT = "text";

    /** sql 步骤默认单步超时（毫秒） */
    private static final int DEFAULT_SQL_TIMEOUT_MS = 3000;

    /** ${变量引用} 占位符 */
    private static final Pattern DOLLAR_PATTERN = Pattern.compile("\\$\\{([^}]+)}");

    /** #{预编译参数} 占位符 */
    private static final Pattern SHARP_PATTERN = Pattern.compile("#\\{([^}]+)}");

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DslProperties dslProperties;

    @Autowired
    private McpRequestConfigMapper requestConfigMapper;

    @Autowired
    private McpDataSourceMapper dataSourceMapper;

    @Autowired
    private HttpRequestExecutor httpRequestExecutor;

    @Autowired
    private ExternalDataSourceSqlExecutor sqlExecutor;

    /**
     * 执行一段 DSL，返回 output 指向结果的 JSON 文本。
     *
     * @param dslJson DSL 定义 JSON 文本（能力定义里的 dsl 对象）
     * @param input   工具入参，可为 null
     * @return output 指向步骤结果的 JSON 文本
     */
    public String execute(String dslJson, Map<String, Object> input) {
        // 1、解析 DSL。
        JsonNode dsl = parseDsl(dslJson);

        // 2、准备变量上下文：input 与各步骤输出共处一张表，供 ${} / #{} 统一寻址。
        Map<String, Object> variables = new LinkedHashMap<String, Object>();
        variables.put(VAR_INPUT, input == null ? new LinkedHashMap<String, Object>() : input);

        // 3、计算全链路截止时间，按顺序执行每个步骤。
        long deadline = System.currentTimeMillis() + dslProperties.getTotalTimeoutMs();
        for (JsonNode step : dsl.path("steps")) {
            Object stepResult = executeStep(step, variables, deadline);
            variables.put(step.path("id").asText(), stepResult);
        }

        // 4、把 output 指向的步骤结果序列化为 JSON 文本，作为工具返回内容。
        return toJsonText(variables.get(dsl.path("output").asText()));
    }

    /**
     * 静态校验 DSL 定义，保存与发布时各调用一次。
     *
     * @param dslJson DSL 定义 JSON 文本
     */
    public void validate(String dslJson) {
        validate(parseDsl(dslJson));
    }

    /**
     * 按顺序执行单个步骤。
     *
     * @param step      步骤定义
     * @param variables 变量上下文
     * @param deadline  全链路截止时间戳（毫秒）
     * @return 步骤输出
     */
    private Object executeStep(JsonNode step, Map<String, Object> variables, long deadline) {
        String type = step.path("type").asText();
        if (STEP_HTTP.equals(type)) {
            return executeHttpStep(step, variables, deadline);
        }
        if (STEP_SQL.equals(type)) {
            return executeSqlStep(step, variables, deadline);
        }
        if (STEP_TEMPLATE.equals(type)) {
            return executeTemplateStep(step, variables);
        }
        return executePickStep(step, variables);
    }

    /**
     * 执行 http 步骤：按 requestId 复用请求配置，只允许引用已发布配置。
     *
     * @param step      步骤定义
     * @param variables 变量上下文
     * @param deadline  全链路截止时间戳（毫秒）
     * @return 结构化响应（status/data/body）
     */
    private Object executeHttpStep(JsonNode step, Map<String, Object> variables, long deadline) {
        // 1、按 requestId 取已发布的请求配置。
        String requestId = step.path("requestId").asText();
        McpRequestConfigEntity config = requestConfigMapper.selectByRequestId(requestId);
        if (config == null || !CapabilityConstant.LIFECYCLE_PUBLISHED.equals(config.getLifecycle())) {
            throw paramError("http 步骤引用的请求配置不存在或未发布：" + requestId);
        }

        // 2、解析 params，值里可引用 ${input.x} / ${步骤id.x}。
        Map<String, Object> params = resolveParamMap(step.path("params"), variables);

        // 3、单步超时不得超过全链路剩余时间（读取超时再由请求配置兜底）。
        return httpRequestExecutor.execute(config, params, remainingMillis(step, deadline, null));
    }

    /**
     * 执行 sql 步骤：只读账号 + 预编译参数，maxRows/超时受配置上限约束。
     *
     * @param step      步骤定义
     * @param variables 变量上下文
     * @param deadline  全链路截止时间戳（毫秒）
     * @return 只读查询的结构化结果
     */
    private Object executeSqlStep(JsonNode step, Map<String, Object> variables, long deadline) {
        // 1、数据源必须存在，运行时执行器会再校验其已发布状态。
        String datasourceKey = step.path("datasourceKey").asText();
        if (dataSourceMapper.selectByKey(datasourceKey) == null) {
            throw paramError("sql 步骤引用的数据源不存在：" + datasourceKey);
        }

        // 2、组装解析作用域：变量上下文 + 本步骤 params。
        Map<String, Object> scope = new LinkedHashMap<String, Object>(variables);
        scope.putAll(resolveParamMap(step.path("params"), variables));

        // 3、#{expr} 换成预编译占位 ?，取值按顺序收集为绑定参数（防注入）。
        List<Object> boundParams = new ArrayList<Object>();
        String sql = buildPreparedSql(step.path("sql").asText(), scope, boundParams);

        // 4、行数与超时受配置上限约束，再交给只读执行器。
        int maxRows = normalizeMaxRows(step.path("maxRows"));
        Integer timeoutSeconds = toSeconds(remainingMillis(step, deadline, DEFAULT_SQL_TIMEOUT_MS));
        return sqlExecutor.query(datasourceKey, sql, boundParams, maxRows, timeoutSeconds);
    }

    /**
     * 执行 template 步骤：纯字符串替换，输出 {@code {text: ...}}。
     *
     * @param step      步骤定义
     * @param variables 变量上下文
     * @return 渲染结果
     */
    private Object executeTemplateStep(JsonNode step, Map<String, Object> variables) {
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put(FIELD_TEXT, replaceDollarVariables(step.path("text").asText(), variables));
        return result;
    }

    /**
     * 执行 pick 步骤：按路径从指定前序步骤输出里取子集。
     *
     * @param step      步骤定义
     * @param variables 变量上下文
     * @return 取出的子集
     */
    private Object executePickStep(JsonNode step, Map<String, Object> variables) {
        return resolvePath(variables.get(step.path("from").asText()), step.path("path").asText());
    }

    /**
     * 把 SQL 里的 #{expr} 换成预编译占位 ?，并按顺序收集绑定参数。
     *
     * @param sqlTemplate SQL 模板
     * @param scope       变量解析作用域
     * @param boundParams 输出：绑定参数列表
     * @return 带 ? 占位的可执行 SQL
     */
    private String buildPreparedSql(String sqlTemplate, Map<String, Object> scope, List<Object> boundParams) {
        Matcher matcher = SHARP_PATTERN.matcher(sqlTemplate);
        StringBuffer buffer = new StringBuffer();
        while (matcher.find()) {
            boundParams.add(resolvePath(scope, matcher.group(1).trim()));
            matcher.appendReplacement(buffer, "?");
        }
        matcher.appendTail(buffer);
        return buffer.toString();
    }

    /**
     * 解析 params 对象：每个值都支持 ${} 引用。
     *
     * @param paramsNode params 节点
     * @param variables  变量上下文
     * @return 解析后的参数
     */
    private Map<String, Object> resolveParamMap(JsonNode paramsNode, Map<String, Object> variables) {
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        if (paramsNode == null || !paramsNode.isObject()) {
            return result;
        }
        Iterator<Map.Entry<String, JsonNode>> fields = paramsNode.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> field = fields.next();
            result.put(field.getKey(), resolveParamValue(field.getValue(), variables));
        }
        return result;
    }

    /**
     * 解析单个参数值：非字符串原样透传；整串是一个 ${} 引用时保留原始类型；否则按字符串替换。
     *
     * @param valueNode 参数值节点
     * @param variables 变量上下文
     * @return 解析结果
     */
    private Object resolveParamValue(JsonNode valueNode, Map<String, Object> variables) {
        if (!valueNode.isTextual()) {
            return objectMapper.convertValue(valueNode, Object.class);
        }
        String text = valueNode.asText();
        Matcher matcher = DOLLAR_PATTERN.matcher(text);
        if (matcher.matches()) {
            return resolvePath(variables, matcher.group(1).trim());
        }
        return replaceDollarVariables(text, variables);
    }

    /**
     * 把文本里的 ${expr} 替换为取值字符串。
     *
     * @param template  模板文本
     * @param variables 变量上下文
     * @return 替换后的文本
     */
    private String replaceDollarVariables(String template, Map<String, Object> variables) {
        if (template == null || template.isEmpty()) {
            return template == null ? "" : template;
        }
        Matcher matcher = DOLLAR_PATTERN.matcher(template);
        StringBuffer buffer = new StringBuffer();
        while (matcher.find()) {
            Object value = resolvePath(variables, matcher.group(1).trim());
            matcher.appendReplacement(buffer, Matcher.quoteReplacement(value == null ? "" : String.valueOf(value)));
        }
        matcher.appendTail(buffer);
        return buffer.toString();
    }

    /**
     * 计算单步可用超时：取步骤 timeoutMs、默认值与全链路剩余时间三者中的最小值。
     *
     * @param step       步骤定义
     * @param deadline   全链路截止时间戳（毫秒）
     * @param defaultMs  默认单步超时，可为 null 表示不设默认
     * @return 单步超时（毫秒）
     */
    private Integer remainingMillis(JsonNode step, long deadline, Integer defaultMs) {
        long remaining = deadline - System.currentTimeMillis();
        if (remaining <= 0) {
            throw new BusinessException(CommonErrorCode.SYSTEM_ERROR.getCode(), "DSL 执行超时");
        }
        int stepTimeout = step.hasNonNull("timeoutMs") ? step.path("timeoutMs").asInt() : Integer.MAX_VALUE;
        if (defaultMs != null) {
            stepTimeout = Math.min(stepTimeout, defaultMs);
        }
        return (int) Math.min(stepTimeout, remaining);
    }

    /**
     * 规范化 sql 步骤返回行数，要求落在 1 ~ maxMaxRows 之间。
     *
     * @param maxRowsNode maxRows 节点
     * @return 最终行数
     */
    private int normalizeMaxRows(JsonNode maxRowsNode) {
        if (maxRowsNode.isMissingNode() || maxRowsNode.isNull()) {
            return dslProperties.getDefaultMaxRows();
        }
        int maxRows = maxRowsNode.asInt();
        if (maxRows <= 0 || maxRows > dslProperties.getMaxMaxRows()) {
            throw paramError("maxRows 必须在 1 ~ " + dslProperties.getMaxMaxRows() + " 之间");
        }
        return maxRows;
    }

    /**
     * 毫秒转秒，向上取整，最小 1 秒。
     *
     * @param millis 毫秒
     * @return 秒数；传入为空或不大于 0 时返回 null，交由执行器用默认值
     */
    private Integer toSeconds(Integer millis) {
        if (millis == null || millis <= 0) {
            return null;
        }
        return Math.max(1, (int) ((millis + 999L) / 1000L));
    }

    /**
     * 校验 DSL 定义：版本、步骤唯一与顺序引用、必填字段、SQL 只读。
     *
     * @param dsl DSL 定义根节点
     */
    private void validate(JsonNode dsl) {
        // 1、版本号必须匹配。
        if (dsl.path("dslVersion").asInt() != SUPPORTED_DSL_VERSION) {
            throw paramError("DSL 版本必须为 " + SUPPORTED_DSL_VERSION);
        }

        // 2、steps 必须是非空数组。
        JsonNode steps = dsl.path("steps");
        if (!steps.isArray() || steps.isEmpty()) {
            throw paramError("DSL 必须包含非空的 steps 数组");
        }

        // 3、逐步骤校验；通过后其 id 才允许被后续步骤引用（保证只引用前序）。
        Set<String> knownVars = new HashSet<String>();
        knownVars.add(VAR_INPUT);
        for (JsonNode step : steps) {
            validateStep(step, knownVars);
        }

        // 4、output 必须指向某个已定义的步骤（不能是保留名 input）。
        String output = dsl.path("output").asText();
        if (output.isEmpty() || VAR_INPUT.equals(output) || !knownVars.contains(output)) {
            throw paramError("output 必须指向已定义的步骤 id");
        }
    }

    /**
     * 校验单个步骤。
     *
     * @param step      步骤定义
     * @param knownVars 当前可引用的变量集合（含 input 与前序步骤 id）
     */
    private void validateStep(JsonNode step, Set<String> knownVars) {
        // 1、步骤 id 必须存在、唯一，且不能占用保留名 input。
        String id = step.path("id").asText();
        if (id.trim().isEmpty()) {
            throw paramError("步骤 id 不能为空");
        }
        if (VAR_INPUT.equals(id)) {
            throw paramError("步骤 id 不能使用保留名 input");
        }
        if (knownVars.contains(id)) {
            throw paramError("步骤 id 重复：" + id);
        }

        // 2、类型必须受支持，再按类型校验必填字段与引用。
        String type = step.path("type").asText();
        if (STEP_HTTP.equals(type)) {
            validateHttpStep(step, knownVars, id);
        } else if (STEP_SQL.equals(type)) {
            validateSqlStep(step, knownVars, id);
        } else if (STEP_TEMPLATE.equals(type)) {
            validateDollarRefs(requireText(step, "text"), knownVars, id);
        } else if (STEP_PICK.equals(type)) {
            validatePickStep(step, knownVars, id);
        } else {
            throw paramError("不支持的步骤类型：" + type);
        }

        // 3、本步骤通过校验后，其 id 才能被后续步骤引用。
        knownVars.add(id);
    }

    /**
     * 校验 http 步骤：params 引用在前、超时合法、requestId 存在。
     *
     * @param step      步骤定义
     * @param knownVars 可引用变量集合
     * @param stepId    步骤 id
     */
    private void validateHttpStep(JsonNode step, Set<String> knownVars, String stepId) {
        validateParamRefs(step.path("params"), knownVars, stepId);
        validateTimeout(step, stepId);

        String requestId = requireText(step, "requestId");
        if (requestConfigMapper.selectByRequestId(requestId) == null) {
            throw paramError("http 步骤引用的请求配置不存在：" + requestId);
        }
    }

    /**
     * 校验 sql 步骤：本地语法与引用先校验（快速失败），再校验数据源存在。
     *
     * @param step      步骤定义
     * @param knownVars 可引用变量集合
     * @param stepId    步骤 id
     */
    private void validateSqlStep(JsonNode step, Set<String> knownVars, String stepId) {
        String sql = requireText(step, "sql");
        validateSharpRefs(sql, knownVars, stepId);
        validateParamRefs(step.path("params"), knownVars, stepId);
        normalizeMaxRows(step.path("maxRows")); // 复用运行时同一套范围校验，此处忽略返回值
        validateTimeout(step, stepId);

        // 把 #{} 换成 ? 后再做只读 AST 校验，只允许单条 SELECT。
        sqlExecutor.validateReadonlySql(SHARP_PATTERN.matcher(sql).replaceAll("?"));

        String datasourceKey = requireText(step, "datasourceKey");
        if (dataSourceMapper.selectByKey(datasourceKey) == null) {
            throw paramError("sql 步骤引用的数据源不存在：" + datasourceKey);
        }
    }

    /**
     * 校验 pick 步骤：from 必须是前序步骤，path 语法可解析。
     *
     * @param step      步骤定义
     * @param knownVars 可引用变量集合
     * @param stepId    步骤 id
     */
    private void validatePickStep(JsonNode step, Set<String> knownVars, String stepId) {
        String from = requireText(step, "from");
        if (!knownVars.contains(from)) {
            throw paramError("pick 步骤的 from 必须引用前序步骤：" + from + where(stepId));
        }
        parsePath(requireText(step, "path"));
    }

    /**
     * 校验 params 对象里所有文本值上的 ${} 引用。
     *
     * @param paramsNode params 节点
     * @param knownVars  可引用变量集合
     * @param stepId     步骤 id
     */
    private void validateParamRefs(JsonNode paramsNode, Set<String> knownVars, String stepId) {
        if (paramsNode == null || !paramsNode.isObject()) {
            return;
        }
        Iterator<JsonNode> values = paramsNode.elements();
        while (values.hasNext()) {
            JsonNode value = values.next();
            if (value.isTextual()) {
                validateDollarRefs(value.asText(), knownVars, stepId);
            }
        }
    }

    /**
     * 校验文本里所有 ${} 引用的首段在可引用集合内。
     *
     * @param text      文本
     * @param knownVars 可引用变量集合
     * @param stepId    步骤 id
     */
    private void validateDollarRefs(String text, Set<String> knownVars, String stepId) {
        checkRefs(DOLLAR_PATTERN, text, knownVars, stepId);
    }

    /**
     * 校验文本里所有 #{} 引用的首段在可引用集合内。
     *
     * @param text      文本
     * @param knownVars 可引用变量集合
     * @param stepId    步骤 id
     */
    private void validateSharpRefs(String text, Set<String> knownVars, String stepId) {
        checkRefs(SHARP_PATTERN, text, knownVars, stepId);
    }

    /**
     * 通用引用校验：逐个匹配占位符，检查引用首段是否为已执行的前序步骤或 input。
     *
     * @param pattern   占位符正则
     * @param text      文本
     * @param knownVars 可引用变量集合
     * @param stepId    步骤 id
     */
    private void checkRefs(Pattern pattern, String text, Set<String> knownVars, String stepId) {
        if (text == null) {
            return;
        }
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            String expr = matcher.group(1).trim();
            String first = firstSegment(expr);
            if (!knownVars.contains(first)) {
                throw paramError("变量引用了不存在或未执行的步骤：" + expr + where(stepId));
            }
        }
    }

    /**
     * 校验 timeoutMs 必须大于 0。
     *
     * @param step   步骤定义
     * @param stepId 步骤 id
     */
    private void validateTimeout(JsonNode step, String stepId) {
        JsonNode node = step.path("timeoutMs");
        if (node.isMissingNode() || node.isNull()) {
            return;
        }
        if (node.asInt() <= 0) {
            throw paramError("timeoutMs 必须大于 0" + where(stepId));
        }
    }

    /**
     * 取步骤的必填文本字段，为空则报错。
     *
     * @param step  步骤定义
     * @param field 字段名
     * @return 字段值
     */
    private String requireText(JsonNode step, String field) {
        String value = step.path(field).asText();
        if (value == null || value.trim().isEmpty()) {
            throw paramError("步骤缺少必填字段：" + field);
        }
        return value;
    }

    /**
     * 解析 DSL JSON 文本。
     *
     * @param dslJson DSL JSON 文本
     * @return 根节点
     */
    private JsonNode parseDsl(String dslJson) {
        if (dslJson == null || dslJson.trim().isEmpty()) {
            throw paramError("DSL 定义不能为空");
        }
        try {
            return objectMapper.readTree(dslJson);
        } catch (Exception exception) {
            throw paramError("DSL 定义不是合法的 JSON");
        }
    }

    /**
     * 序列化 DSL 输出为 JSON 文本。
     *
     * @param value 输出值
     * @return JSON 文本，值为 null 时返回 "null"
     */
    private String toJsonText(Object value) {
        if (value == null) {
            return "null";
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception exception) {
            throw new BusinessException(CommonErrorCode.SYSTEM_ERROR.getCode(), "DSL 输出序列化失败");
        }
    }

    /**
     * 按路径取值，路径子集为 {@code a.b[0].c}。
     *
     * @param root 根对象（Map/List/标量）
     * @param path 路径
     * @return 取值，任一层为空时返回 null
     */
    private Object resolvePath(Object root, String path) {
        if (root == null || path == null || path.isEmpty()) {
            return root;
        }
        Object current = root;
        for (Object token : parsePath(path)) {
            current = stepInto(current, token);
            if (current == null) {
                return null;
            }
        }
        return current;
    }

    /**
     * 解析路径为属性名与下标两类 token 序列。
     *
     * @param path 路径
     * @return token 序列，属性名为 String，下标为 Integer
     */
    private List<Object> parsePath(String path) {
        List<Object> tokens = new ArrayList<Object>();
        StringBuilder name = new StringBuilder();
        int index = 0;
        while (index < path.length()) {
            char current = path.charAt(index);
            if (current == '.') {
                appendName(tokens, name);
                index++;
            } else if (current == '[') {
                appendName(tokens, name);
                int end = path.indexOf(']', index);
                if (end < 0) {
                    throw paramError("路径格式不正确：" + path);
                }
                tokens.add(parseIndex(path.substring(index + 1, end).trim()));
                index = end + 1;
            } else {
                name.append(current);
                index++;
            }
        }
        appendName(tokens, name);
        return tokens;
    }

    /**
     * 把累计的属性名加入 token 序列并清空缓冲。
     *
     * @param tokens token 序列
     * @param name   属性名缓冲
     */
    private void appendName(List<Object> tokens, StringBuilder name) {
        if (name.length() > 0) {
            tokens.add(name.toString());
            name.setLength(0);
        }
    }

    /**
     * 解析下标数字。
     *
     * @param text 数字文本
     * @return 下标
     */
    private Integer parseIndex(String text) {
        try {
            return Integer.valueOf(text);
        } catch (NumberFormatException exception) {
            throw paramError("路径下标必须是数字：" + text);
        }
    }

    /**
     * 按 token 向下走一层。
     *
     * @param current 当前对象
     * @param token   属性名或下标
     * @return 下一层对象，类型不匹配或越界时返回 null
     */
    private Object stepInto(Object current, Object token) {
        if (token instanceof Integer) {
            if (!(current instanceof List)) {
                return null;
            }
            List<?> list = (List<?>) current;
            int index = (Integer) token;
            return index >= 0 && index < list.size() ? list.get(index) : null;
        }
        if (current instanceof Map) {
            return ((Map<?, ?>) current).get(String.valueOf(token));
        }
        return null;
    }

    /**
     * 取引用表达式的首段（用于判断引用的是 input 还是某步骤）。
     *
     * @param expr 引用表达式，如 {@code s1.data.id} 或 {@code rows[0].cnt}
     * @return 首段
     */
    private String firstSegment(String expr) {
        int end = expr.length();
        int dot = expr.indexOf('.');
        if (dot >= 0) {
            end = Math.min(end, dot);
        }
        int bracket = expr.indexOf('[');
        if (bracket >= 0) {
            end = Math.min(end, bracket);
        }
        return expr.substring(0, end);
    }

    /**
     * 构造参数错误业务异常。
     *
     * @param message 错误信息
     * @return 业务异常
     */
    private BusinessException paramError(String message) {
        return new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), message);
    }

    /**
     * 拼出步骤定位信息，便于错误提示。
     *
     * @param stepId 步骤 id
     * @return 定位信息
     */
    private String where(String stepId) {
        return stepId == null ? "" : "（步骤 " + stepId + "）";
    }
}
