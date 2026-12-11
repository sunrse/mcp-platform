package com.zjj.mcp.datasource.pojo.vo;

import com.zjj.mcp.datasource.entity.McpDataSourceEntity;
import lombok.Data;

import java.util.Date;

/**
 * 外部数据源展示信息（不含密码）。
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class DataSourceRes {

    private Long id;
    private String datasourceKey;
    private String name;
    private String dbType;
    private String jdbcUrl;
    private String username;
    private String extraJdbcProps;
    private String description;
    /** 生命周期：DRAFT/PUBLISHED/OFFLINE */
    private String lifecycle;
    private Long lastOperatorId;
    private Date createTime;
    private Date updateTime;

    /**
     * 把数据源实体转换成响应，刻意不返回密码字段。
     *
     * @param entity 数据源实体
     * @return 数据源响应
     */
    public static DataSourceRes fromEntity(McpDataSourceEntity entity) {
        DataSourceRes res = new DataSourceRes();
        res.setId(entity.getId());
        res.setDatasourceKey(entity.getDatasourceKey());
        res.setName(entity.getName());
        res.setDbType(entity.getDbType());
        res.setJdbcUrl(entity.getJdbcUrl());
        res.setUsername(entity.getUsername());
        res.setExtraJdbcProps(entity.getExtraJdbcProps());
        res.setDescription(entity.getDescription());
        res.setLifecycle(entity.getLifecycle());
        res.setLastOperatorId(entity.getLastOperatorId());
        res.setCreateTime(entity.getCreateTime());
        res.setUpdateTime(entity.getUpdateTime());
        return res;
    }
}
