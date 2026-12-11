package com.zjj.mcp.datasource.controller;

import com.zjj.mcp.common.apires.ApiResponse;
import com.zjj.mcp.common.apires.PageResult;
import com.zjj.mcp.datasource.pojo.dto.DataSourceSaveReq;
import com.zjj.mcp.datasource.pojo.vo.DataSourceRes;
import com.zjj.mcp.datasource.service.DataSourceService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 后台数据源管理接口。
 *
 * @author zhoucx 2026/12/05
 */
@RestController
@RequestMapping("/api/datasources")
public class DataSourceController {

    @Autowired
    private DataSourceService dataSourceService;

    /**
     * 分页查询数据源。
     *
     * @param keyword   名称或编码的模糊匹配关键字，可为空
     * @param lifecycle 生命周期，可为空
     * @param page      页码，从 1 开始
     * @param size      每页条数
     * @return 数据源分页结果
     */
    @GetMapping
    public ApiResponse<PageResult<DataSourceRes>> pageDataSources(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String lifecycle,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.success(dataSourceService.pageDataSources(keyword, lifecycle, page, size));
    }

    /**
     * 查询数据源详情。
     *
     * @param id 数据源ID
     * @return 数据源详情
     */
    @GetMapping("/{id}")
    public ApiResponse<DataSourceRes> getDataSource(@PathVariable Long id) {
        return ApiResponse.success(dataSourceService.getDataSource(id));
    }

    /**
     * 新增数据源。
     *
     * @param req 数据源保存请求
     * @return 新增后的数据源详情
     */
    @PostMapping
    public ApiResponse<DataSourceRes> createDataSource(@Valid @RequestBody DataSourceSaveReq req) {
        return ApiResponse.success(dataSourceService.createDataSource(req));
    }

    /**
     * 修改数据源。
     *
     * @param id  数据源ID
     * @param req 数据源保存请求
     * @return 修改后的数据源详情
     */
    @PutMapping("/{id}")
    public ApiResponse<DataSourceRes> updateDataSource(@PathVariable Long id,
                                                       @Valid @RequestBody DataSourceSaveReq req) {
        return ApiResponse.success(dataSourceService.updateDataSource(id, req));
    }

    /**
     * 发布数据源，发布前做连通性与只读校验。
     *
     * @param id 数据源ID
     * @return 空成功响应
     */
    @PostMapping("/{id}/publish")
    public ApiResponse<Void> publishDataSource(@PathVariable Long id) {
        dataSourceService.publishDataSource(id);
        return ApiResponse.success();
    }

    /**
     * 下线数据源。
     *
     * @param id 数据源ID
     * @return 空成功响应
     */
    @PostMapping("/{id}/offline")
    public ApiResponse<Void> offlineDataSource(@PathVariable Long id) {
        dataSourceService.offlineDataSource(id);
        return ApiResponse.success();
    }

    /**
     * 删除数据源。
     *
     * @param id 数据源ID
     * @return 空成功响应
     */
    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteDataSource(@PathVariable Long id) {
        dataSourceService.deleteDataSource(id);
        return ApiResponse.success();
    }

    /**
     * 用请求里的连接信息测试连通性与只读账号（保存前的表单测试）。
     *
     * @param req 数据源保存请求
     * @return 空成功响应
     */
    @PostMapping("/test")
    public ApiResponse<Void> testConnection(@Valid @RequestBody DataSourceSaveReq req) {
        dataSourceService.testConnection(req);
        return ApiResponse.success();
    }

    /**
     * 用已保存的连接信息测试连通性与只读账号。
     *
     * @param id 数据源ID
     * @return 空成功响应
     */
    @PostMapping("/{id}/test")
    public ApiResponse<Void> testConnection(@PathVariable Long id) {
        dataSourceService.testConnection(id);
        return ApiResponse.success();
    }
}
