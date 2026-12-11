package com.zjj.mcp.requestconfig.service.impl;

import com.zjj.mcp.common.apires.CommonErrorCode;
import com.zjj.mcp.common.apires.PageResult;
import com.zjj.mcp.common.exception.BusinessException;
import com.zjj.mcp.datasource.support.DataSourcePasswordCodec;
import com.zjj.mcp.requestconfig.entity.McpRequestConfigEntity;
import com.zjj.mcp.requestconfig.mapper.McpRequestConfigMapper;
import com.zjj.mcp.requestconfig.pojo.dto.RequestConfigSaveReq;
import com.zjj.mcp.requestconfig.pojo.vo.RequestConfigRes;
import com.zjj.mcp.requestconfig.pojo.vo.RequestConfigTrialRes;
import com.zjj.mcp.requestconfig.service.RequestConfigService;
import com.zjj.mcp.requestconfig.support.HttpRequestExecutor;
import com.zjj.mcp.security.LoginUserContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * HTTP 请求配置管理业务实现类。
 *
 * @author zhoucx 2026/12/05
 */
@Service
public class RequestConfigServiceImpl implements RequestConfigService {

    /** 每页最多允许查询的条数，防止一次拉全表 */
    private static final int MAX_PAGE_SIZE = 100;

    /** 未填超时时落库的默认值，与库表 NOT NULL DEFAULT 保持一致，避免插入 null 报错 */
    private static final int DEFAULT_CONNECT_TIMEOUT_MS = 3000;
    private static final int DEFAULT_READ_TIMEOUT_MS = 5000;

    private static final String LIFECYCLE_DRAFT = "DRAFT";
    private static final String LIFECYCLE_PUBLISHED = "PUBLISHED";
    private static final String LIFECYCLE_OFFLINE = "OFFLINE";

    @Autowired
    private McpRequestConfigMapper requestConfigMapper;

    @Autowired
    private HttpRequestExecutor httpRequestExecutor;

    @Autowired
    private DataSourcePasswordCodec passwordCodec;

    /**
     * 分页查询请求配置。
     *
     * @param keyword   名称或编码的模糊匹配关键字，可为空
     * @param lifecycle 生命周期，可为空
     * @param page      页码，从 1 开始
     * @param size      每页条数
     * @return 请求配置分页结果
     */
    @Override
    public PageResult<RequestConfigRes> pageRequestConfigs(String keyword, String lifecycle, int page, int size) {
        // 1、校验并纠正分页参数。
        int safePage = page < 1 ? 1 : page;
        int safeSize = size < 1 ? 10 : Math.min(size, MAX_PAGE_SIZE);

        // 2、整理查询条件。
        String safeKeyword = isEmpty(keyword) ? null : keyword.trim();
        String safeLifecycle = isEmpty(lifecycle) ? null : lifecycle.trim();

        // 3、查总数与当前页数据。
        long total = requestConfigMapper.countPage(safeKeyword, safeLifecycle);
        List<McpRequestConfigEntity> entityList = requestConfigMapper.selectPage(safeKeyword, safeLifecycle,
                (safePage - 1) * safeSize, safeSize);

        // 4、转换成响应。
        List<RequestConfigRes> resList = new ArrayList<RequestConfigRes>();
        for (McpRequestConfigEntity entity : entityList) {
            resList.add(RequestConfigRes.fromEntity(entity));
        }
        return new PageResult<RequestConfigRes>(total, resList);
    }

    /**
     * 查询请求配置详情。
     *
     * @param id 请求配置ID
     * @return 请求配置详情
     */
    @Override
    public RequestConfigRes getRequestConfig(Long id) {
        return RequestConfigRes.fromEntity(requireRequestConfig(id));
    }

    /**
     * 新增请求配置，初始为草稿状态。
     *
     * @param req 请求配置保存请求
     * @return 新增后的请求配置详情
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public RequestConfigRes createRequestConfig(RequestConfigSaveReq req) {
        // 1、校验请求编码不能重复。
        String requestId = req.getRequestId().trim();
        if (requestConfigMapper.selectByRequestId(requestId) != null) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "请求编码已存在：" + requestId);
        }

        // 2、校验方法、超时与请求头/默认参数格式。
        McpRequestConfigEntity entity = buildEntity(req);
        entity.setRequestId(requestId);
        entity.setHeaders(encodeHeaders(req.getHeaders(), null));
        entity.setLifecycle(LIFECYCLE_DRAFT);
        entity.setCreatorId(LoginUserContext.currentUserId());

        // 3、保存并返回详情。
        requestConfigMapper.insert(entity);
        return getRequestConfig(entity.getId());
    }

    /**
     * 修改请求配置，只有草稿或已下线状态可以修改。
     *
     * @param id  请求配置ID
     * @param req 请求配置保存请求
     * @return 修改后的请求配置详情
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public RequestConfigRes updateRequestConfig(Long id, RequestConfigSaveReq req) {
        // 1、确认请求配置存在且处于可编辑状态。
        McpRequestConfigEntity config = requireRequestConfig(id);
        if (!isEditable(config.getLifecycle())) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "只有草稿或已下线状态的请求配置可以编辑");
        }

        // 2、校验可改字段。
        McpRequestConfigEntity update = buildEntity(req);
        update.setId(id);
        update.setHeaders(encodeHeaders(req.getHeaders(), config));

        // 3、更新并返回最新详情。
        requestConfigMapper.update(update);
        return getRequestConfig(id);
    }

    /**
     * 发布请求配置（草稿/已下线 → 已发布）。
     *
     * @param id 请求配置ID
     */
    @Override
    public void publishRequestConfig(Long id) {
        // 1、确认请求配置存在。
        McpRequestConfigEntity config = requireRequestConfig(id);

        // 2、已经发布的不能重复发布。
        if (LIFECYCLE_PUBLISHED.equals(config.getLifecycle())) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "请求配置已处于发布状态");
        }

        // 3、更新生命周期。
        requestConfigMapper.updateLifecycle(id, LIFECYCLE_PUBLISHED);
    }

    /**
     * 下线请求配置（已发布 → 已下线）。
     *
     * @param id 请求配置ID
     */
    @Override
    public void offlineRequestConfig(Long id) {
        // 1、确认请求配置存在且处于已发布状态。
        McpRequestConfigEntity config = requireRequestConfig(id);
        if (!LIFECYCLE_PUBLISHED.equals(config.getLifecycle())) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "只有已发布的请求配置可以下线");
        }

        // 2、更新生命周期。
        requestConfigMapper.updateLifecycle(id, LIFECYCLE_OFFLINE);
    }

    /**
     * 删除请求配置，只有草稿或已下线状态可以删除。
     *
     * @param id 请求配置ID
     */
    @Override
    public void deleteRequestConfig(Long id) {
        // 1、确认请求配置存在。
        McpRequestConfigEntity config = requireRequestConfig(id);

        // 2、已发布的必须先下线。
        if (LIFECYCLE_PUBLISHED.equals(config.getLifecycle())) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "已发布的请求配置请先下线再删除");
        }

        // 3、删除。
        requestConfigMapper.deleteById(id);
    }

    /**
     * 试调请求配置，记录耗时与状态码。
     *
     * @param id     请求配置ID
     * @param params 本次试调参数，可为 null
     * @return 试调结果
     */
    @Override
    public RequestConfigTrialRes trialRun(Long id, Map<String, Object> params) {
        // 1、确认请求配置存在。
        McpRequestConfigEntity config = requireRequestConfig(id);

        // 2、执行一次真实请求并统计耗时。
        long startTime = System.currentTimeMillis();
        Map<String, Object> result = httpRequestExecutor.execute(config, params, null);
        long durationMs = System.currentTimeMillis() - startTime;

        // 3、组装试调结果。
        RequestConfigTrialRes res = new RequestConfigTrialRes();
        res.setStatus((Integer) result.get("status"));
        res.setDurationMs(durationMs);
        res.setBody(String.valueOf(result.get("body")));
        return res;
    }

    /**
     * 用保存请求构建实体，并校验方法、超时与 JSON 文本格式。
     *
     * @param req 请求配置保存请求
     * @return 请求配置实体
     */
    private McpRequestConfigEntity buildEntity(RequestConfigSaveReq req) {
        // 1、校验 HTTP 方法。
        String method = req.getMethod().trim().toUpperCase();
        if (!"GET".equals(method) && !"POST".equals(method) && !"PUT".equals(method) && !"DELETE".equals(method)) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "请求方法只支持 GET/POST/PUT/DELETE");
        }

        // 2、校验超时为正数。
        validateTimeout(req.getConnectTimeoutMs(), "连接超时");
        validateTimeout(req.getReadTimeoutMs(), "读取超时");

        // 3、组装实体。
        McpRequestConfigEntity entity = new McpRequestConfigEntity();
        entity.setName(req.getName().trim());
        entity.setMethod(method);
        entity.setUrl(req.getUrl().trim());
        entity.setBodyTemplate(emptyToNull(req.getBodyTemplate()));
        entity.setParamsDefault(emptyToNull(req.getParamsDefault()));
        entity.setConnectTimeoutMs(req.getConnectTimeoutMs() == null
                ? DEFAULT_CONNECT_TIMEOUT_MS : req.getConnectTimeoutMs());
        entity.setReadTimeoutMs(req.getReadTimeoutMs() == null
                ? DEFAULT_READ_TIMEOUT_MS : req.getReadTimeoutMs());
        entity.setDescription(req.getDescription());
        entity.setCategory(req.getCategory());
        return entity;
    }

    /**
     * 处理请求头落库值：留空表示清空；等于掩码表示用户没改，沿用原密文；否则加密新值。
     *
     * @param headers   本次提交的请求头
     * @param oldEntity 原配置（新增时为 null）
     * @return 落库的请求头密文
     */
    private String encodeHeaders(String headers, McpRequestConfigEntity oldEntity) {
        if (isEmpty(headers)) {
            return null;
        }
        if (RequestConfigRes.MASK.equals(headers.trim())) {
            return oldEntity == null ? null : oldEntity.getHeaders();
        }
        return passwordCodec.encrypt(headers.trim());
    }

    /**
     * 校验超时值。
     *
     * @param timeoutMs 超时毫秒值，可为空
     * @param fieldName 字段名，用于提示
     */
    private void validateTimeout(Integer timeoutMs, String fieldName) {
        if (timeoutMs != null && timeoutMs <= 0) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), fieldName + "必须大于 0");
        }
    }

    /**
     * 按主键查询请求配置，不存在时抛 404。
     *
     * @param id 请求配置ID
     * @return 请求配置实体
     */
    private McpRequestConfigEntity requireRequestConfig(Long id) {
        McpRequestConfigEntity config = requestConfigMapper.selectById(id);
        if (config == null) {
            throw new BusinessException(CommonErrorCode.NOT_FOUND);
        }
        return config;
    }

    /**
     * 判断请求配置是否处于可编辑状态（草稿或已下线）。
     *
     * @param lifecycle 生命周期
     * @return true 表示可编辑
     */
    private boolean isEditable(String lifecycle) {
        return LIFECYCLE_DRAFT.equals(lifecycle) || LIFECYCLE_OFFLINE.equals(lifecycle);
    }

    /**
     * 判断字符串是否为空。
     *
     * @param value 字符串
     * @return true 表示为空
     */
    private boolean isEmpty(String value) {
        return value == null || value.trim().isEmpty();
    }

    /**
     * 空字符串转 null，避免把空串写进 JSON 字段。
     *
     * @param value 字符串
     * @return 处理后字符串
     */
    private String emptyToNull(String value) {
        return isEmpty(value) ? null : value.trim();
    }
}
