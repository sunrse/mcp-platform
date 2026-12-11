package com.zjj.mcp.datasource.entity;

import lombok.Data;

import java.util.Date;

/**
 * 外部只读数据源实体，对应 mcp_data_source 表。
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class McpDataSourceEntity {

    private Long id;
    private String datasourceKey;
    private String name;
    private String dbType;
    private String jdbcUrl;
    private String username;
    /** AES-GCM 加密后的密码，密钥来自环境变量 */
    private String passwordEncrypted;
    private String extraJdbcProps;
    private String description;
    /** 生命周期：DRAFT/PUBLISHED/OFFLINE */
    private String lifecycle;
    private Long lastOperatorId;
    private Date createTime;
    private Date updateTime;
}
