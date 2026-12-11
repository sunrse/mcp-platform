package com.zjj.mcp.builtin;

import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.zjj.mcp.capability.constant.CapabilityConstant;
import com.zjj.mcp.capability.entity.McpCapabilityEntity;
import com.zjj.mcp.capability.mapper.McpCapabilityMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * 内置能力启动同步任务。
 *
 * <p>代码里的内置工具注册中心是唯一事实源：应用每次启动都把内置工具幂等写入 mcp_capability，
 * 固定 source=BUILTIN、lifecycle=PUBLISHED、visibility=PUBLIC，只同步 name / description / definition，
 * 表内不可编辑、不可删除。同步可重复执行，不产生重复数据。</p>
 *
 * @author zhoucx 2026/12/05
 */
@Component
public class BuiltinCapabilityRunner implements ApplicationRunner {

    private static final Logger logger = LoggerFactory.getLogger(BuiltinCapabilityRunner.class);

    /** 内置能力在能力广场里的固定分类 */
    private static final String BUILTIN_CATEGORY = "内置工具";

    @Autowired
    private BuiltinToolRegistry builtinToolRegistry;

    @Autowired
    private McpCapabilityMapper capabilityMapper;

    /**
     * 应用启动后把内置工具同步到 mcp_capability。
     *
     * @param args 启动参数
     */
    @Override
    public void run(ApplicationArguments args) {
        // 1、逐个内置工具构建能力记录并幂等入库。
        for (BuiltinToolHandler handler : builtinToolRegistry.all()) {
            McpCapabilityEntity entity = new McpCapabilityEntity();
            entity.setCapabilityType(CapabilityConstant.TYPE_TOOL);
            entity.setCapabilityCode(handler.capabilityCode());
            entity.setName(handler.name());
            entity.setDescription(handler.description());
            entity.setCategory(BUILTIN_CATEGORY);
            entity.setSource(CapabilityConstant.SOURCE_BUILTIN);
            entity.setDefinition(buildDefinition(handler));
            entity.setLifecycle(CapabilityConstant.LIFECYCLE_PUBLISHED);
            entity.setVisibility(CapabilityConstant.VISIBILITY_PUBLIC);
            capabilityMapper.upsertBuiltin(entity);
        }
        logger.info("内置能力启动同步完成：{} 个", builtinToolRegistry.all().size());
    }

    /**
     * 构建内置能力的 definition：{@code {"builtin":"工具编码","inputSchema":{...}}}。
     *
     * @param handler 内置工具处理器
     * @return definition JSON 文本
     */
    private String buildDefinition(BuiltinToolHandler handler) {
        JSONObject definition = new JSONObject();
        definition.set("builtin", handler.capabilityCode());
        definition.set("inputSchema", JSONUtil.parseObj(handler.inputSchema()));
        return definition.toString();
    }
}
