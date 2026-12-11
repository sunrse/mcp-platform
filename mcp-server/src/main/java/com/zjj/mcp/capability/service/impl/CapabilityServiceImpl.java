package com.zjj.mcp.capability.service.impl;

import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zjj.mcp.capability.constant.CapabilityConstant;
import com.zjj.mcp.capability.entity.McpCapabilityEntity;
import com.zjj.mcp.capability.mapper.McpCapabilityMapper;
import com.zjj.mcp.capability.mapper.McpRoleCapabilityMapper;
import com.zjj.mcp.capability.pojo.dto.CapabilitySaveReq;
import com.zjj.mcp.capability.pojo.vo.CapabilityRes;
import com.zjj.mcp.capability.service.CapabilityService;
import com.zjj.mcp.common.apires.CommonErrorCode;
import com.zjj.mcp.common.apires.PageResult;
import com.zjj.mcp.common.exception.BusinessException;
import com.zjj.mcp.mcp.McpCapabilityRegistrar;
import com.zjj.mcp.runtime.CapabilityDslEngine;
import com.zjj.mcp.security.LoginUserContext;
import com.zjj.mcp.token.mapper.McpTokenCapabilityMapper;
import io.modelcontextprotocol.spec.McpSchema;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.List;

/**
 * 能力管理业务实现类。
 *
 * @author zhoucx 2026/12/05
 */
@Service
public class CapabilityServiceImpl implements CapabilityService {

    /** 每页最多允许查询的条数，防止一次拉全表 */
    private static final int MAX_PAGE_SIZE = 100;

    @Autowired
    private McpCapabilityMapper capabilityMapper;

    @Autowired
    private McpRoleCapabilityMapper roleCapabilityMapper;

    @Autowired
    private McpTokenCapabilityMapper tokenCapabilityMapper;

    @Autowired
    private McpCapabilityRegistrar capabilityRegistrar;

    @Autowired
    private CapabilityDslEngine capabilityDslEngine;

    @Autowired
    @Qualifier("mcpServerObjectMapper")
    private ObjectMapper objectMapper;

    /**
     * 分页查询能力。
     *
     * @param capabilityType 能力类型，可为空
     * @param keyword        名称或编码的模糊匹配关键字，可为空
     * @param lifecycle      生命周期，可为空
     * @param page           页码，从 1 开始
     * @param size           每页条数
     * @return 能力分页结果
     */
    @Override
    public PageResult<CapabilityRes> pageCapabilities(String capabilityType, String keyword, String lifecycle,
                                                     int page, int size) {
        // 1、校验并纠正分页参数。
        int safePage = page < 1 ? 1 : page;
        int safeSize = size < 1 ? 10 : Math.min(size, MAX_PAGE_SIZE);

        // 2、整理查询条件。
        String safeType = isEmpty(capabilityType) ? null : capabilityType.trim();
        String safeKeyword = isEmpty(keyword) ? null : keyword.trim();
        String safeLifecycle = isEmpty(lifecycle) ? null : lifecycle.trim();

        // 3、查总数与当前页数据。
        long total = capabilityMapper.countPage(safeType, safeKeyword, safeLifecycle, null);
        List<McpCapabilityEntity> entityList = capabilityMapper.selectPage(safeType, safeKeyword, safeLifecycle, null,
                (safePage - 1) * safeSize, safeSize);

        // 4、转换成响应。
        List<CapabilityRes> resList = new ArrayList<CapabilityRes>();
        for (McpCapabilityEntity entity : entityList) {
            resList.add(CapabilityRes.fromEntity(entity));
        }
        return new PageResult<CapabilityRes>(total, resList);
    }

    /**
     * 分页查询当前登录人创建的能力（创作空间用）。
     *
     * @param capabilityType 能力类型，可为空
     * @param keyword        名称或编码的模糊匹配关键字，可为空
     * @param lifecycle      生命周期，可为空
     * @param page           页码，从 1 开始
     * @param size           每页条数
     * @return 能力分页结果
     */
    @Override
    public PageResult<CapabilityRes> pageMyCapabilities(String capabilityType, String keyword, String lifecycle,
                                                        int page, int size) {
        // 1、确定当前登录人，缺失说明未经鉴权（正常由拦截器保证）。
        Long ownerId = LoginUserContext.currentUserId();
        if (ownerId == null) {
            throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
        }

        // 2、校验并纠正分页参数、整理查询条件。
        int safePage = page < 1 ? 1 : page;
        int safeSize = size < 1 ? 10 : Math.min(size, MAX_PAGE_SIZE);
        String safeType = isEmpty(capabilityType) ? null : capabilityType.trim();
        String safeKeyword = isEmpty(keyword) ? null : keyword.trim();
        String safeLifecycle = isEmpty(lifecycle) ? null : lifecycle.trim();

        // 3、只查自己创建的能力。
        long total = capabilityMapper.countPage(safeType, safeKeyword, safeLifecycle, ownerId);
        List<McpCapabilityEntity> entityList = capabilityMapper.selectPage(safeType, safeKeyword, safeLifecycle,
                ownerId, (safePage - 1) * safeSize, safeSize);

        // 4、转换成响应。
        List<CapabilityRes> resList = new ArrayList<CapabilityRes>();
        for (McpCapabilityEntity entity : entityList) {
            resList.add(CapabilityRes.fromEntity(entity));
        }
        return new PageResult<CapabilityRes>(total, resList);
    }

    /**
     * 校验能力由该用户创建，否则抛 403。
     *
     * @param id     能力ID
     * @param userId 期望的创建人用户ID
     */
    @Override
    public void requireCapabilityOwner(Long id, Long userId) {
        McpCapabilityEntity capability = requireCapability(id);
        if (userId == null || !userId.equals(capability.getOwnerId())) {
            throw new BusinessException(CommonErrorCode.FORBIDDEN.getCode(), "只能操作自己创建的能力");
        }
    }

    /**
     * 查询能力详情。
     *
     * @param id 能力ID
     * @return 能力详情
     */
    @Override
    public CapabilityRes getCapability(Long id) {
        return CapabilityRes.fromEntity(requireCapability(id));
    }

    /**
     * 新增能力，初始为草稿状态。
     *
     * @param req 能力保存请求
     * @return 新增后的能力详情
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public CapabilityRes createCapability(CapabilitySaveReq req) {
        // 1、校验能力类型。
        String type = normalizeType(req.getCapabilityType());

        // 2、校验能力编码不能重复。
        String code = req.getCapabilityCode().trim();
        if (capabilityMapper.selectByTypeAndCode(type, code) != null) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "同类型下能力编码已存在");
        }

        // 3、校验能力定义与可见性、限流。
        validateDefinition(type, req.getDefinition());
        String visibility = normalizeVisibility(req.getVisibility());
        validateRateLimit(req.getRateLimitPerMinute());

        // 4、保存能力，用户创建的能力 source=USER、lifecycle=DRAFT。
        McpCapabilityEntity entity = new McpCapabilityEntity();
        entity.setCapabilityType(type);
        entity.setCapabilityCode(code);
        entity.setName(req.getName().trim());
        entity.setDescription(req.getDescription());
        entity.setCategory(req.getCategory());
        entity.setSource(CapabilityConstant.SOURCE_USER);
        entity.setDefinition(req.getDefinition());
        entity.setLifecycle(CapabilityConstant.LIFECYCLE_DRAFT);
        entity.setVisibility(visibility);
        entity.setOwnerId(LoginUserContext.currentUserId());
        entity.setRateLimitPerMinute(req.getRateLimitPerMinute());
        capabilityMapper.insert(entity);

        // 5、返回新增后的详情。
        return getCapability(entity.getId());
    }

    /**
     * 修改能力，只有草稿或已下线状态可以修改。
     *
     * @param id  能力ID
     * @param req 能力保存请求
     * @return 修改后的能力详情
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public CapabilityRes updateCapability(Long id, CapabilitySaveReq req) {
        // 1、确认能力存在，且不是内置能力。
        McpCapabilityEntity capability = requireCapability(id);
        if (CapabilityConstant.SOURCE_BUILTIN.equals(capability.getSource())) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "内置能力由代码注册中心维护，不允许修改");
        }

        // 2、只有草稿或已下线状态可以编辑。
        if (!isEditable(capability.getLifecycle())) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "只有草稿或已下线状态的能力可以编辑");
        }

        // 3、校验能力定义与可见性、限流（类型与编码创建后不可改）。
        validateDefinition(capability.getCapabilityType(), req.getDefinition());
        String visibility = normalizeVisibility(req.getVisibility());
        validateRateLimit(req.getRateLimitPerMinute());

        // 4、更新可编辑字段。
        McpCapabilityEntity update = new McpCapabilityEntity();
        update.setId(id);
        update.setName(req.getName().trim());
        update.setDescription(req.getDescription());
        update.setCategory(req.getCategory());
        update.setDefinition(req.getDefinition());
        update.setVisibility(visibility);
        update.setRateLimitPerMinute(req.getRateLimitPerMinute());
        capabilityMapper.update(update);

        // 5、返回最新详情。
        return getCapability(id);
    }

    /**
     * 发布能力（草稿/已下线 → 已发布）。
     *
     * @param id 能力ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void publishCapability(Long id) {
        // 1、确认能力存在。
        McpCapabilityEntity capability = requireCapability(id);

        // 2、已经发布的能力不需要重复发布。
        if (CapabilityConstant.LIFECYCLE_PUBLISHED.equals(capability.getLifecycle())) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "能力已处于发布状态");
        }

        // 3、发布前再做一次静态校验，避免草稿期间定义被改坏。
        validateDefinition(capability.getCapabilityType(), capability.getDefinition());

        // 4、更新生命周期。
        capabilityMapper.updateLifecycle(id, CapabilityConstant.LIFECYCLE_PUBLISHED);

        // 5、事务提交后再注册并广播变更（回滚时不能注册），本实例与其它实例一起同步。
        afterCommit(() -> capabilityRegistrar.publishChange(id));
    }

    /**
     * 下线能力（已发布 → 已下线）。
     *
     * @param id 能力ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void offlineCapability(Long id) {
        // 1、确认能力存在。
        McpCapabilityEntity capability = requireCapability(id);

        // 2、只有已发布的能力可以下线。
        if (!CapabilityConstant.LIFECYCLE_PUBLISHED.equals(capability.getLifecycle())) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "只有已发布的能力可以下线");
        }

        // 3、更新生命周期。
        capabilityMapper.updateLifecycle(id, CapabilityConstant.LIFECYCLE_OFFLINE);

        // 4、事务提交后从 MCP 服务端注销并广播变更，本实例与其它实例一起同步。
        afterCommit(() -> capabilityRegistrar.publishChange(id));
    }

    /**
     * 删除能力，只有草稿或已下线状态可以删除。
     *
     * @param id 能力ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteCapability(Long id) {
        // 1、确认能力存在，且不是内置能力。
        McpCapabilityEntity capability = requireCapability(id);
        if (CapabilityConstant.SOURCE_BUILTIN.equals(capability.getSource())) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "内置能力不允许删除");
        }

        // 2、已发布的能力必须先下线。
        if (CapabilityConstant.LIFECYCLE_PUBLISHED.equals(capability.getLifecycle())) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "已发布的能力请先下线再删除");
        }

        // 3、清理角色能力授权与 Token 能力勾选，再删能力。
        roleCapabilityMapper.deleteByCapability(capability.getCapabilityType(), capability.getCapabilityCode());
        tokenCapabilityMapper.deleteByCapability(capability.getCapabilityType(), capability.getCapabilityCode());
        capabilityMapper.deleteById(id);
    }

    /**
     * 注册事务提交后的回调。
     *
     * <p>能力注册/注销会影响 MCP 内存注册表且要广播给其它实例，必须等事务提交后才能做，
     * 否则事务回滚时各实例会注册一个数据库里并不存在的能力。</p>
     *
     * @param action 提交后要执行的动作
     */
    private void afterCommit(Runnable action) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }

    /**
     * 按主键查询能力，不存在时抛 404。
     *
     * @param id 能力ID
     * @return 能力实体
     */
    private McpCapabilityEntity requireCapability(Long id) {
        McpCapabilityEntity capability = capabilityMapper.selectById(id);
        if (capability == null) {
            throw new BusinessException(CommonErrorCode.NOT_FOUND);
        }
        return capability;
    }

    /**
     * 校验能力类型是否在支持范围内。
     *
     * @param capabilityType 能力类型
     * @return 规范化后的能力类型
     */
    private String normalizeType(String capabilityType) {
        if (isEmpty(capabilityType)) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "能力类型不能为空");
        }
        String type = capabilityType.trim().toUpperCase();
        if (!CapabilityConstant.ALL_TYPES.contains(type)) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "不支持的能力类型：" + capabilityType);
        }
        return type;
    }

    /**
     * 规范化可见性，为空按私有处理。
     *
     * @param visibility 可见性
     * @return 规范化后的可见性
     */
    private String normalizeVisibility(String visibility) {
        if (isEmpty(visibility)) {
            return CapabilityConstant.VISIBILITY_PRIVATE;
        }
        String value = visibility.trim().toUpperCase();
        if (!CapabilityConstant.VISIBILITY_PRIVATE.equals(value)
                && !CapabilityConstant.VISIBILITY_PUBLIC.equals(value)) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "可见性只能是 PRIVATE 或 PUBLIC");
        }
        return value;
    }

    /**
     * 校验限流值。
     *
     * @param rateLimitPerMinute 每分钟调用上限，可为空
     */
    private void validateRateLimit(Integer rateLimitPerMinute) {
        if (rateLimitPerMinute != null && rateLimitPerMinute <= 0) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "每分钟调用上限必须大于 0");
        }
    }

    /**
     * 校验能力定义 JSON 合法，且包含该类型必填的顶层字段。
     *
     * @param capabilityType 能力类型
     * @param definition     能力定义 JSON 文本
     */
    private void validateDefinition(String capabilityType, String definition) {
        // 1、定义不能为空。
        if (isEmpty(definition)) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "能力定义不能为空");
        }

        // 2、必须是合法 JSON 对象。
        JSONObject json;
        try {
            json = JSONUtil.parseObj(definition);
        } catch (Exception exception) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "能力定义必须是合法的 JSON 对象");
        }

        // 3、按类型校验必填字段，工具类再交给 DSL 引擎做脚本级校验。
        if (CapabilityConstant.TYPE_TOOL.equals(capabilityType)) {
            if (!json.containsKey("inputSchema")) {
                throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "TOOL 定义必须包含 inputSchema");
            }
            // inputSchema 必须能解析成 JSON Schema，避免坏定义到启动/调用时才暴露（同 McpCapabilityListService.toTool 的转换）。
            try {
                JsonNode schemaNode = objectMapper.readTree(String.valueOf(json.get("inputSchema")));
                // JSON null / 缺值会得到 NullNode，convertValue 会返回 null 而不抛，必须显式拒绝。
                if (schemaNode == null || schemaNode.isNull()) {
                    throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "TOOL 的 inputSchema 不能为空");
                }
                objectMapper.convertValue(schemaNode, McpSchema.JsonSchema.class);
            } catch (BusinessException exception) {
                throw exception;
            } catch (Exception exception) {
                throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "TOOL 的 inputSchema 不是合法的 JSON Schema");
            }
            if (!json.containsKey("dsl") && !json.containsKey("builtin")) {
                throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "TOOL 定义必须包含 dsl 或 builtin");
            }
            Object dsl = json.get("dsl");
            if (dsl != null) {
                if (!(dsl instanceof JSONObject)) {
                    throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "TOOL 的 dsl 必须是 JSON 对象");
                }
                capabilityDslEngine.validate(dsl.toString());
            }
        } else if (CapabilityConstant.TYPE_PROMPT.equals(capabilityType)) {
            if (!json.containsKey("template")) {
                throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "PROMPT 定义必须包含 template");
            }
        } else if (CapabilityConstant.TYPE_RESOURCE.equals(capabilityType)) {
            if (!json.containsKey("mimeType")) {
                throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "RESOURCE 定义必须包含 mimeType");
            }
            if (!json.containsKey("contentText") && !json.containsKey("objectKey")) {
                throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(),
                        "RESOURCE 定义必须包含 contentText 或 objectKey");
            }
        } else if (CapabilityConstant.TYPE_SKILL.equals(capabilityType)) {
            if (!json.containsKey("objectKey")) {
                throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "SKILL 定义必须包含 objectKey");
            }
        }
    }

    /**
     * 判断能力是否处于可编辑状态（草稿或已下线）。
     *
     * @param lifecycle 生命周期
     * @return true 表示可编辑
     */
    private boolean isEditable(String lifecycle) {
        return CapabilityConstant.LIFECYCLE_DRAFT.equals(lifecycle)
                || CapabilityConstant.LIFECYCLE_OFFLINE.equals(lifecycle);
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
}
