package com.zjj.mcp.requestconfig.controller;

import com.zjj.mcp.common.apires.ApiResponse;
import com.zjj.mcp.common.apires.PageResult;
import com.zjj.mcp.requestconfig.pojo.dto.RequestConfigSaveReq;
import com.zjj.mcp.requestconfig.pojo.vo.RequestConfigRes;
import com.zjj.mcp.requestconfig.pojo.vo.RequestConfigTrialRes;
import com.zjj.mcp.requestconfig.service.RequestConfigService;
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

import java.util.Map;

/**
 * 后台 HTTP 请求配置管理接口。
 *
 * @author zhoucx 2026/12/05
 */
@RestController
@RequestMapping("/api/request-configs")
public class RequestConfigController {

    @Autowired
    private RequestConfigService requestConfigService;

    /**
     * 分页查询请求配置。
     *
     * @param keyword   名称或编码的模糊匹配关键字，可为空
     * @param lifecycle 生命周期，可为空
     * @param page      页码，从 1 开始
     * @param size      每页条数
     * @return 请求配置分页结果
     */
    @GetMapping
    public ApiResponse<PageResult<RequestConfigRes>> pageRequestConfigs(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String lifecycle,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.success(requestConfigService.pageRequestConfigs(keyword, lifecycle, page, size));
    }

    /**
     * 查询请求配置详情。
     *
     * @param id 请求配置ID
     * @return 请求配置详情
     */
    @GetMapping("/{id}")
    public ApiResponse<RequestConfigRes> getRequestConfig(@PathVariable Long id) {
        return ApiResponse.success(requestConfigService.getRequestConfig(id));
    }

    /**
     * 新增请求配置。
     *
     * @param req 请求配置保存请求
     * @return 新增后的请求配置详情
     */
    @PostMapping
    public ApiResponse<RequestConfigRes> createRequestConfig(@Valid @RequestBody RequestConfigSaveReq req) {
        return ApiResponse.success(requestConfigService.createRequestConfig(req));
    }

    /**
     * 修改请求配置。
     *
     * @param id  请求配置ID
     * @param req 请求配置保存请求
     * @return 修改后的请求配置详情
     */
    @PutMapping("/{id}")
    public ApiResponse<RequestConfigRes> updateRequestConfig(@PathVariable Long id,
                                                            @Valid @RequestBody RequestConfigSaveReq req) {
        return ApiResponse.success(requestConfigService.updateRequestConfig(id, req));
    }

    /**
     * 发布请求配置。
     *
     * @param id 请求配置ID
     * @return 空成功响应
     */
    @PostMapping("/{id}/publish")
    public ApiResponse<Void> publishRequestConfig(@PathVariable Long id) {
        requestConfigService.publishRequestConfig(id);
        return ApiResponse.success();
    }

    /**
     * 下线请求配置。
     *
     * @param id 请求配置ID
     * @return 空成功响应
     */
    @PostMapping("/{id}/offline")
    public ApiResponse<Void> offlineRequestConfig(@PathVariable Long id) {
        requestConfigService.offlineRequestConfig(id);
        return ApiResponse.success();
    }

    /**
     * 删除请求配置。
     *
     * @param id 请求配置ID
     * @return 空成功响应
     */
    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteRequestConfig(@PathVariable Long id) {
        requestConfigService.deleteRequestConfig(id);
        return ApiResponse.success();
    }

    /**
     * 试调请求配置。
     *
     * @param id     请求配置ID
     * @param params 本次试调参数，可为空
     * @return 试调结果（状态码、耗时、响应体）
     */
    @PostMapping("/{id}/trial")
    public ApiResponse<RequestConfigTrialRes> trialRun(@PathVariable Long id,
                                                       @RequestBody(required = false) Map<String, Object> params) {
        return ApiResponse.success(requestConfigService.trialRun(id, params));
    }
}
