package com.zjj.mcp.datasource.support;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zjj.mcp.common.apires.CommonErrorCode;
import com.zjj.mcp.common.exception.BusinessException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

/**
 * 外部数据源连通性与只读账号校验组件。
 *
 * <p>「拒绝有写权限的连接」的落地：测试连接时用 {@code SHOW GRANTS FOR CURRENT_USER()} 读出该账号的授权，
 * 只要出现写权限关键字就判定为可写账号并拒绝，保证运行时只连只读库。</p>
 *
 * @author zhoucx 2026/12/05
 */
@Component
public class DataSourceConnectionTester {

    /** 判定账号可写的授权关键字 */
    private static final String[] WRITE_PRIVILEGES = {"INSERT", "UPDATE", "DELETE", "DROP", "CREATE", "ALTER",
            "ALL PRIVILEGES", "GRANT OPTION"};

    private static final int CONNECT_TIMEOUT_SECONDS = 5;

    @Autowired
    private ObjectMapper objectMapper;

    /**
     * 校验该连接可用且账号只读。
     *
     * @param jdbcUrl        JDBC 连接地址
     * @param username       连接账号
     * @param password       连接密码明文
     * @param extraJdbcProps 附加 JDBC 参数 JSON 文本，可为空
     */
    public void testReadonlyConnection(String jdbcUrl, String username, String password, String extraJdbcProps) {
        // 1、构造连接参数。
        Properties properties = buildProperties(username, password, extraJdbcProps);

        // 2、建立连接后先执行一次轻量查询，确认连接真的可用。
        try (Connection connection = DriverManager.getConnection(jdbcUrl, properties)) {
            executeValidationQuery(connection);

            // 3、读取账号授权，出现写权限就拒绝。
            validateReadonlyGrants(connection);
        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "数据源连接失败：" + exception.getMessage());
        }
    }

    /**
     * 组装 JDBC 连接参数。
     *
     * @param username       连接账号
     * @param password       连接密码
     * @param extraJdbcProps 附加 JDBC 参数 JSON 文本
     * @return 连接参数
     */
    private Properties buildProperties(String username, String password, String extraJdbcProps) {
        Properties properties = new Properties();
        properties.put("user", username);
        properties.put("password", password == null ? "" : password);
        properties.put("connectTimeout", String.valueOf(CONNECT_TIMEOUT_SECONDS * 1000));
        for (Map.Entry<String, Object> entry : parseExtraProps(extraJdbcProps).entrySet()) {
            if (entry.getValue() != null) {
                properties.put(entry.getKey(), String.valueOf(entry.getValue()));
            }
        }
        return properties;
    }

    /**
     * 执行轻量校验查询，确认连接可用。
     *
     * @param connection 数据库连接
     * @throws Exception 查询异常
     */
    private void executeValidationQuery(Connection connection) throws Exception {
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("select 1")) {
            resultSet.next();
        }
    }

    /**
     * 读取当前账号授权并校验只读。
     *
     * @param connection 数据库连接
     * @throws Exception 读取授权异常
     */
    private void validateReadonlyGrants(Connection connection) throws Exception {
        List<String> grantLines = new ArrayList<String>();
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("show grants for current_user()")) {
            ResultSetMetaData metaData = resultSet.getMetaData();
            while (resultSet.next()) {
                for (int columnIndex = 1; columnIndex <= metaData.getColumnCount(); columnIndex++) {
                    Object value = resultSet.getObject(columnIndex);
                    if (value != null) {
                        grantLines.add(String.valueOf(value).toUpperCase(Locale.ROOT));
                    }
                }
            }
        }

        // shortcut: 用授权文本关键字判定可写账号，够用且直观；若需覆盖更细的权限模型再改为解析授权结构。
        for (String grant : grantLines) {
            for (String privilege : WRITE_PRIVILEGES) {
                if (grant.contains(privilege)) {
                    throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(),
                            "该账号具有写权限（" + privilege + "），数据源必须使用只读账号");
                }
            }
        }
    }

    /**
     * 解析附加 JDBC 参数 JSON。
     *
     * @param extraJdbcProps JSON 文本
     * @return 参数 Map
     */
    private Map<String, Object> parseExtraProps(String extraJdbcProps) {
        if (extraJdbcProps == null || extraJdbcProps.trim().isEmpty()) {
            return new LinkedHashMap<String, Object>();
        }
        try {
            return objectMapper.readValue(extraJdbcProps, new TypeReference<Map<String, Object>>() {
            });
        } catch (Exception exception) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "附加 JDBC 参数必须是 JSON 对象");
        }
    }
}
