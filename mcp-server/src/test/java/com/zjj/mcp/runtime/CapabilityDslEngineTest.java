package com.zjj.mcp.runtime;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zjj.mcp.common.exception.BusinessException;
import com.zjj.mcp.datasource.entity.McpDataSourceEntity;
import com.zjj.mcp.datasource.mapper.McpDataSourceMapper;
import com.zjj.mcp.datasource.support.ExternalDataSourceSqlExecutor;
import com.zjj.mcp.requestconfig.entity.McpRequestConfigEntity;
import com.zjj.mcp.requestconfig.mapper.McpRequestConfigMapper;
import com.zjj.mcp.requestconfig.support.HttpRequestExecutor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * {@link CapabilityDslEngine} 单元测试：覆盖静态校验规则与变量/路径解析。
 *
 * <p>对应设计 §13 验收用例 7：sql 传入写语句被拒、maxRows 超限被拒。</p>
 *
 * @author zhoucx 2026/12/05
 */
class CapabilityDslEngineTest {

    private CapabilityDslEngine engine;

    private McpRequestConfigMapper requestConfigMapper;

    private McpDataSourceMapper dataSourceMapper;

    private HttpRequestExecutor httpRequestExecutor;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 组装被测引擎：SQL 执行器用真实实现（只读 AST 校验是核心逻辑），其余外部依赖用 Mock。
     */
    @BeforeEach
    void setUp() {
        requestConfigMapper = mock(McpRequestConfigMapper.class);
        dataSourceMapper = mock(McpDataSourceMapper.class);
        httpRequestExecutor = mock(HttpRequestExecutor.class);

        engine = new CapabilityDslEngine();
        ReflectionTestUtils.setField(engine, "objectMapper", objectMapper);
        ReflectionTestUtils.setField(engine, "dslProperties", new DslProperties());
        ReflectionTestUtils.setField(engine, "requestConfigMapper", requestConfigMapper);
        ReflectionTestUtils.setField(engine, "dataSourceMapper", dataSourceMapper);
        ReflectionTestUtils.setField(engine, "httpRequestExecutor", httpRequestExecutor);
        ReflectionTestUtils.setField(engine, "sqlExecutor", new ExternalDataSourceSqlExecutor());

        when(dataSourceMapper.selectByKey(anyString())).thenReturn(new McpDataSourceEntity());
    }

    /**
     * template + pick 流程：验证变量替换、pick 取路径与 output 序列化。
     */
    @Test
    void executeTemplateAndPick() {
        String dsl = "{\"dslVersion\":1,\"steps\":["
                + "{\"id\":\"s1\",\"type\":\"template\",\"text\":\"hi ${input.name}\"},"
                + "{\"id\":\"s2\",\"type\":\"pick\",\"from\":\"s1\",\"path\":\"text\"}],"
                + "\"output\":\"s2\"}";
        Map<String, Object> input = new LinkedHashMap<String, Object>();
        input.put("name", "tom");

        assertEquals("\"hi tom\"", engine.execute(dsl, input));
    }

    /**
     * http + pick 带下标路径：验证 http 步骤复用请求配置、路径子集 a.b[0].c 与原始类型保留。
     */
    @Test
    void executeHttpThenPickWithIndex() {
        McpRequestConfigEntity config = new McpRequestConfigEntity();
        config.setLifecycle("PUBLISHED");
        when(requestConfigMapper.selectByRequestId("R1")).thenReturn(config);

        Map<String, Object> response = new LinkedHashMap<String, Object>();
        response.put("status", 200);
        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("rows", List.of(Map.of("cnt", 7)));
        response.put("data", data);
        when(httpRequestExecutor.execute(any(), any(), any())).thenReturn(response);

        String dsl = "{\"dslVersion\":1,\"steps\":["
                + "{\"id\":\"s1\",\"type\":\"http\",\"requestId\":\"R1\"},"
                + "{\"id\":\"s2\",\"type\":\"pick\",\"from\":\"s1\",\"path\":\"data.rows[0].cnt\"}],"
                + "\"output\":\"s2\"}";

        assertEquals("7", engine.execute(dsl, new LinkedHashMap<String, Object>()));
    }

    /**
     * sql 步骤传入写语句：静态校验必须拒绝（只允许单条 SELECT）。
     */
    @Test
    void validateRejectsWriteSql() {
        String dsl = "{\"dslVersion\":1,\"steps\":["
                + "{\"id\":\"s1\",\"type\":\"sql\",\"datasourceKey\":\"biz_ro\",\"sql\":\"delete from orders\"}],"
                + "\"output\":\"s1\"}";

        assertThrows(BusinessException.class, () -> engine.validate(dsl));
    }

    /**
     * sql 步骤 maxRows 超过上限：静态校验必须拒绝。
     */
    @Test
    void validateRejectsMaxRowsOverLimit() {
        String dsl = "{\"dslVersion\":1,\"steps\":["
                + "{\"id\":\"s1\",\"type\":\"sql\",\"datasourceKey\":\"biz_ro\","
                + "\"sql\":\"select * from orders\",\"maxRows\":2000}],"
                + "\"output\":\"s1\"}";

        assertThrows(BusinessException.class, () -> engine.validate(dsl));
    }

    /**
     * 引用尚未执行（后置）的步骤：静态校验必须拒绝。
     */
    @Test
    void validateRejectsForwardReference() {
        String dsl = "{\"dslVersion\":1,\"steps\":["
                + "{\"id\":\"s1\",\"type\":\"template\",\"text\":\"x ${s2.text}\"},"
                + "{\"id\":\"s2\",\"type\":\"template\",\"text\":\"ok\"}],"
                + "\"output\":\"s1\"}";

        assertThrows(BusinessException.class, () -> engine.validate(dsl));
    }

    /**
     * 合法定义必须通过校验。
     */
    @Test
    void validateAcceptsValidDefinition() {
        String dsl = "{\"dslVersion\":1,\"steps\":["
                + "{\"id\":\"s1\",\"type\":\"sql\",\"datasourceKey\":\"biz_ro\","
                + "\"sql\":\"select count(*) as cnt from orders where user_id = #{input.userId}\"},"
                + "{\"id\":\"s2\",\"type\":\"template\",\"text\":\"count=${s1.rows[0].cnt}\"}],"
                + "\"output\":\"s2\"}";

        engine.validate(dsl);
    }
}
