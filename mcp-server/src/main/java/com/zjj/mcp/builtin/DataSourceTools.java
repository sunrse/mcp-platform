package com.zjj.mcp.builtin;

import com.zjj.mcp.common.apires.CommonErrorCode;
import com.zjj.mcp.common.exception.BusinessException;
import com.zjj.mcp.datasource.entity.McpDataSourceEntity;
import com.zjj.mcp.datasource.mapper.McpDataSourceMapper;
import com.zjj.mcp.datasource.support.ExternalDataSourceSqlExecutor;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 内置数据源工具集：一个类放两个工具，方法上 {@code @Tool}、参数上 {@code @ToolParam}，schema 自动生成。
 *
 * <p>照这个类抄就能加新工具：写个 public 方法、挂两行注解；再在 {@link BuiltinToolConstant} 补一条中文展示名即可。</p>
 *
 * @author zhoucx 2026/12/05
 */
@Component
public class DataSourceTools implements BuiltinToolSource {

    @Autowired
    private McpDataSourceMapper dataSourceMapper;

    @Autowired
    private ExternalDataSourceSqlExecutor sqlExecutor;

    /**
     * 列出已发布的外部数据源摘要。
     *
     * @return 数据源摘要列表
     */
    @Tool(name = BuiltinToolConstant.LIST_DATA_SOURCES,
            description = "列出已发布的外部数据源摘要（数据源编码、名称、类型、说明），不返回连接信息与密码。")
    public List<Map<String, Object>> listDataSources() {
        // 只暴露可对外的字段，JDBC 地址、账号、密码一律不下发。
        List<McpDataSourceEntity> entityList = dataSourceMapper.selectPublished();
        List<Map<String, Object>> resultList = new ArrayList<Map<String, Object>>();
        for (McpDataSourceEntity entity : entityList) {
            Map<String, Object> item = new LinkedHashMap<String, Object>();
            item.put("datasource_key", entity.getDatasourceKey());
            item.put("name", entity.getName());
            item.put("db_type", entity.getDbType());
            item.put("description", entity.getDescription());
            resultList.add(item);
        }
        return resultList;
    }

    /**
     * 在指定已发布数据源上执行单条只读 SELECT 查询。
     *
     * @param datasourceKey 数据源编码
     * @param sql           单条 SELECT SQL
     * @param limit         最大返回行数
     * @return 结构化查询结果
     */
    @Tool(name = BuiltinToolConstant.QUERY_DATA_SOURCE,
            description = "在指定已发布数据源上执行单条只读 SELECT 查询，默认返回 100 行，最多 500 行。")
    public Map<String, Object> queryDataSource(
            @ToolParam(description = "数据源编码，可从 list_data_sources 获取") String datasourceKey,
            @ToolParam(description = "单条 SELECT SQL，不允许包含分号") String sql,
            @ToolParam(required = false, description = "最大返回行数，默认 100，最大 500") Integer limit) {
        // 必填参数在边界处校验，避免把空值透传到执行器。
        if (datasourceKey == null || datasourceKey.trim().isEmpty()) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "数据源编码不能为空");
        }
        if (sql == null || sql.trim().isEmpty()) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "SQL 不能为空");
        }
        return sqlExecutor.query(datasourceKey.trim(), sql.trim(), limit);
    }
}
