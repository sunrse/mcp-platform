package com.zjj.mcp.datasource.support;

import com.zaxxer.hikari.HikariDataSource;
import com.zjj.mcp.common.apires.CommonErrorCode;
import com.zjj.mcp.common.exception.BusinessException;
import com.zjj.mcp.runtime.DslProperties;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.Statements;
import net.sf.jsqlparser.statement.select.Select;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 外部数据源只读 SQL 执行器。
 *
 * <p>安全底线：先用 JSqlParser 做 AST 校验只允许单条 SELECT，再以只读连接 + 预编译 Statement 执行，
 * 并强制 maxRows 上限。内置工具 query_data_source 与后续 DSL 的 sql 步骤都复用这里。</p>
 *
 * @author zhoucx 2026/12/05
 */
@Component
public class ExternalDataSourceSqlExecutor {

    private static final int QUERY_TIMEOUT_SECONDS = 30;

    @Autowired
    private ExternalDataSourcePoolManager poolManager;

    @Autowired
    private DslProperties dslProperties;

    /**
     * 在指定已发布数据源上执行单条只读查询。
     *
     * @param datasourceKey 数据源编码
     * @param sql           单条 SELECT SQL
     * @param limit         最大返回行数，为空用默认值
     * @return 结构化查询结果
     */
    public Map<String, Object> query(String datasourceKey, String sql, Integer limit) {
        return query(datasourceKey, sql, Collections.<Object>emptyList(), limit, null);
    }

    /**
     * 在指定已发布数据源上执行单条带预编译参数的只读查询。
     *
     * @param datasourceKey   数据源编码
     * @param sql             单条 SELECT SQL，参数位置用 {@code ?} 占位
     * @param params          预编译参数，按占位顺序绑定，可为空
     * @param limit           最大返回行数，为空用默认值
     * @param timeoutSeconds  查询超时（秒），为空或不大于 0 时用默认值
     * @return 结构化查询结果
     */
    public Map<String, Object> query(String datasourceKey, String sql, List<Object> params, Integer limit,
                                     Integer timeoutSeconds) {
        // 1、校验 SQL 只读与返回行数上限。
        validateReadonlySql(sql);
        int maxRows = normalizeLimit(limit);
        int timeout = timeoutSeconds == null || timeoutSeconds <= 0 ? QUERY_TIMEOUT_SECONDS : timeoutSeconds;

        // 2、从连接池拿只读连接，用预编译 Statement 执行并绑定参数。
        HikariDataSource dataSource = poolManager.getPool(datasourceKey);
        try (Connection connection = dataSource.getConnection()) {
            connection.setReadOnly(true);
            try (PreparedStatement statement = connection.prepareStatement(sql.trim())) {
                statement.setQueryTimeout(timeout);
                if (params != null) {
                    for (int index = 0; index < params.size(); index++) {
                        // shortcut: 复杂类型直接交由 JDBC 处理；DSL 参数约定为标量，遇到对象/数组请在设计期避免。
                        statement.setObject(index + 1, params.get(index));
                    }
                }
                // 多取一行用于判断结果是否被截断。
                statement.setMaxRows(maxRows + 1);
                try (ResultSet resultSet = statement.executeQuery()) {
                    return buildQueryResult(datasourceKey, resultSet, maxRows);
                }
            }
        } catch (Exception exception) {
            throw new BusinessException(CommonErrorCode.SYSTEM_ERROR.getCode(),
                    "只读 SQL 查询失败：" + exception.getMessage());
        }
    }

    /**
     * 校验 SQL 是否为单条只读 SELECT。
     *
     * @param sql SQL 文本
     */
    public void validateReadonlySql(String sql) {
        // 1、非空校验。
        if (sql == null || sql.trim().isEmpty()) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "SQL 不能为空");
        }

        // 2、AST 校验：必须能解析，且只有一条语句，且是 SELECT。
        String trimmed = sql.trim();
        Statements statements;
        try {
            statements = CCJSqlParserUtil.parseStatements(trimmed);
        } catch (Exception exception) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "SQL 解析失败，请检查语法");
        }
        List<Statement> statementList = statements.getStatements();
        if (statementList.size() != 1) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "只允许执行单条 SQL");
        }
        if (!(statementList.get(0) instanceof Select)) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "只允许执行 SELECT 查询");
        }

        // 3、补两道文本防线：导出文件与加锁读都不属于只读查询。
        String lowerSql = trimmed.toLowerCase(Locale.ROOT);
        if (lowerSql.contains("into outfile") || lowerSql.contains("into dumpfile")) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "只读查询不允许导出文件");
        }
        if (lowerSql.contains("for update")) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "只读查询不允许使用 FOR UPDATE");
        }
    }

    /**
     * 规范化查询返回行数。
     *
     * @param limit 传入的行数
     * @return 最终行数上限
     */
    private int normalizeLimit(Integer limit) {
        if (limit == null) {
            // 默认行数读配置，避免改 default-max-rows 后内置工具的默认值不变。
            return dslProperties.getDefaultMaxRows();
        }
        if (limit <= 0) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "limit 必须大于 0");
        }
        // 上限与 DSL 的 maxMaxRows 共用同一配置，避免两处阈值不一致导致静默截断。
        return Math.min(limit, dslProperties.getMaxMaxRows());
    }

    /**
     * 读取 ResultSet 并组装统一查询结果。
     *
     * @param datasourceKey 数据源编码
     * @param resultSet     查询结果集
     * @param maxRows       最大返回行数
     * @return 结构化查询结果
     * @throws Exception JDBC 读取异常
     */
    private Map<String, Object> buildQueryResult(String datasourceKey, ResultSet resultSet,
                                                 int maxRows) throws Exception {
        // 1、取列名。
        ResultSetMetaData metaData = resultSet.getMetaData();
        int columnCount = metaData.getColumnCount();
        List<String> columnList = new ArrayList<String>();
        for (int columnIndex = 1; columnIndex <= columnCount; columnIndex++) {
            columnList.add(metaData.getColumnLabel(columnIndex));
        }

        // 2、逐行读取，超过上限则标记截断。
        List<Map<String, Object>> rowList = new ArrayList<Map<String, Object>>();
        boolean truncated = false;
        while (resultSet.next()) {
            if (rowList.size() >= maxRows) {
                truncated = true;
                break;
            }
            Map<String, Object> row = new LinkedHashMap<String, Object>();
            for (int columnIndex = 1; columnIndex <= columnCount; columnIndex++) {
                row.put(metaData.getColumnLabel(columnIndex), resultSet.getObject(columnIndex));
            }
            rowList.add(row);
        }

        // 3、组装统一结构。
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("datasource_key", datasourceKey);
        result.put("columns", columnList);
        result.put("row_count", rowList.size());
        result.put("max_rows", maxRows);
        result.put("truncated", truncated);
        result.put("rows", rowList);
        return result;
    }
}
