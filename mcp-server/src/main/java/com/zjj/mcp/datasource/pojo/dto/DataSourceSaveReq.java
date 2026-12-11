package com.zjj.mcp.datasource.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 外部数据源新增/修改请求。
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class DataSourceSaveReq {

    /** 数据源编码，DSL 的 sql 步骤按它引用，创建后不可改 */
    @NotBlank(message = "数据源编码不能为空")
    private String datasourceKey;

    /** 数据源名称 */
    @NotBlank(message = "数据源名称不能为空")
    private String name;

    /** 数据库类型，目前仅支持 MYSQL，为空按 MYSQL 处理 */
    private String dbType;

    /** JDBC 连接地址 */
    @NotBlank(message = "JDBC 连接地址不能为空")
    private String jdbcUrl;

    /** 连接账号，必须是只读账号 */
    @NotBlank(message = "连接账号不能为空")
    private String username;

    /** 连接密码明文；修改时留空表示沿用原密码 */
    private String password;

    /** 附加 JDBC 参数 JSON 文本，可为空 */
    private String extraJdbcProps;

    /** 数据源说明 */
    private String description;
}
