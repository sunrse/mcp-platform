package com.zjj.mcp.datasource.service;

import com.zjj.mcp.common.apires.PageResult;
import com.zjj.mcp.datasource.pojo.dto.DataSourceSaveReq;
import com.zjj.mcp.datasource.pojo.vo.DataSourceRes;

/**
 * 外部只读数据源管理业务接口。
 *
 * @author zhoucx 2026/12/05
 */
public interface DataSourceService {

    /**
     * 分页查询数据源。
     *
     * @param keyword   名称或编码的模糊匹配关键字，可为空
     * @param lifecycle 生命周期，可为空
     * @param page      页码，从 1 开始
     * @param size      每页条数
     * @return 数据源分页结果
     */
    PageResult<DataSourceRes> pageDataSources(String keyword, String lifecycle, int page, int size);

    /**
     * 查询数据源详情。
     *
     * @param id 数据源ID
     * @return 数据源详情
     */
    DataSourceRes getDataSource(Long id);

    /**
     * 新增数据源，初始为草稿状态。
     *
     * @param req 数据源保存请求
     * @return 新增后的数据源详情
     */
    DataSourceRes createDataSource(DataSourceSaveReq req);

    /**
     * 修改数据源，只有草稿或已下线状态可以修改。
     *
     * @param id  数据源ID
     * @param req 数据源保存请求
     * @return 修改后的数据源详情
     */
    DataSourceRes updateDataSource(Long id, DataSourceSaveReq req);

    /**
     * 发布数据源（草稿/已下线 → 已发布），发布前做一次连通性与只读校验。
     *
     * @param id 数据源ID
     */
    void publishDataSource(Long id);

    /**
     * 下线数据源（已发布 → 已下线）。
     *
     * @param id 数据源ID
     */
    void offlineDataSource(Long id);

    /**
     * 删除数据源，只有草稿或已下线状态可以删除。
     *
     * @param id 数据源ID
     */
    void deleteDataSource(Long id);

    /**
     * 用请求里的连接信息做连通性与只读校验（保存前的表单测试）。
     *
     * @param req 数据源保存请求
     */
    void testConnection(DataSourceSaveReq req);

    /**
     * 用已保存的连接信息做连通性与只读校验。
     *
     * @param id 数据源ID
     */
    void testConnection(Long id);
}
