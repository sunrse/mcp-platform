package com.zjj.mcp.requestconfig.service;

import com.zjj.mcp.common.apires.PageResult;
import com.zjj.mcp.requestconfig.pojo.dto.RequestConfigSaveReq;
import com.zjj.mcp.requestconfig.pojo.vo.RequestConfigRes;
import com.zjj.mcp.requestconfig.pojo.vo.RequestConfigTrialRes;

import java.util.Map;

/**
 * HTTP 请求配置管理业务接口。
 *
 * @author zhoucx 2026/12/05
 */
public interface RequestConfigService {

    /**
     * 分页查询请求配置。
     *
     * @param keyword   名称或编码的模糊匹配关键字，可为空
     * @param lifecycle 生命周期，可为空
     * @param page      页码，从 1 开始
     * @param size      每页条数
     * @return 请求配置分页结果
     */
    PageResult<RequestConfigRes> pageRequestConfigs(String keyword, String lifecycle, int page, int size);

    /**
     * 查询请求配置详情。
     *
     * @param id 请求配置ID
     * @return 请求配置详情
     */
    RequestConfigRes getRequestConfig(Long id);

    /**
     * 新增请求配置，初始为草稿状态。
     *
     * @param req 请求配置保存请求
     * @return 新增后的请求配置详情
     */
    RequestConfigRes createRequestConfig(RequestConfigSaveReq req);

    /**
     * 修改请求配置，只有草稿或已下线状态可以修改。
     *
     * @param id  请求配置ID
     * @param req 请求配置保存请求
     * @return 修改后的请求配置详情
     */
    RequestConfigRes updateRequestConfig(Long id, RequestConfigSaveReq req);

    /**
     * 发布请求配置（草稿/已下线 → 已发布）。
     *
     * @param id 请求配置ID
     */
    void publishRequestConfig(Long id);

    /**
     * 下线请求配置（已发布 → 已下线）。
     *
     * @param id 请求配置ID
     */
    void offlineRequestConfig(Long id);

    /**
     * 删除请求配置，只有草稿或已下线状态可以删除。
     *
     * @param id 请求配置ID
     */
    void deleteRequestConfig(Long id);

    /**
     * 试调请求配置，记录耗时与状态码。
     *
     * @param id     请求配置ID
     * @param params 本次试调参数，可为 null
     * @return 试调结果
     */
    RequestConfigTrialRes trialRun(Long id, Map<String, Object> params);
}
