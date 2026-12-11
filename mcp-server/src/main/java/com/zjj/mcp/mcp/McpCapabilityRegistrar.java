package com.zjj.mcp.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zjj.mcp.builtin.BuiltinToolHandler;
import com.zjj.mcp.builtin.BuiltinToolRegistry;
import com.zjj.mcp.capability.constant.CapabilityConstant;
import com.zjj.mcp.capability.entity.McpCapabilityEntity;
import com.zjj.mcp.capability.mapper.McpCapabilityMapper;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.server.McpSyncServerExchange;
import io.modelcontextprotocol.spec.McpSchema;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/**
 * MCP 能力注册任务：应用启动后把「内置工具 + 已发布的 Prompt/Resource/Skill」注册到 MCP 服务端。
 *
 * <p>注册的是 SDK 的「全局能力注册表」，只放平台级已发布能力，不放用户私有过滤逻辑；
 * 按 Token 的可见性隔离由 {@link McpGateway} 拦截各 list 方法时完成，
 * 各 call/get/read 方法的 handler 内再走 {@link McpCapabilityCallService} 做一次鉴权（纵深防御）。</p>
 *
 * @author zhoucx 2026/12/05
 */
@Component
public class McpCapabilityRegistrar implements ApplicationRunner, MessageListener {

    private static final Logger logger = LoggerFactory.getLogger(McpCapabilityRegistrar.class);

    /** 能力变更广播频道，多实例共用：任一实例发布/下线后，其它实例据此同步内存注册表 */
    public static final String CHANGE_CHANNEL = "mcp:capability:changed";

    /** 本实例标识：消息里带上它，接收端跳过自己发的消息，避免重复注册 */
    private static final String INSTANCE_ID = UUID.randomUUID().toString();

    @Autowired
    private McpSyncServer mcpSyncServer;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private BuiltinToolRegistry builtinToolRegistry;

    @Autowired
    private McpCapabilityCallService capabilityCallService;

    @Autowired
    private McpCapabilityListService capabilityListService;

    @Autowired
    private McpCapabilityMapper capabilityMapper;

    @Autowired
    @Qualifier("mcpServerObjectMapper")
    private ObjectMapper objectMapper;

    /**
     * 应用启动后注册全部已发布能力，并广播变更通知。
     *
     * @param args 启动参数
     */
    @Override
    public void run(ApplicationArguments args) {
        registerTools();
        registerDynamicCapabilities();
    }

    /**
     * 注册内置工具。
     */
    private void registerTools() {
        for (BuiltinToolHandler handler : builtinToolRegistry.all()) {
            mcpSyncServer.addTool(buildToolSpec(handler));
        }
        logger.info("MCP 内置工具注册完成：{} 个", builtinToolRegistry.all().size());
    }

    /**
     * 启动时注册全部已发布的动态工具 / Prompt / Resource / Skill。
     */
    private void registerDynamicCapabilities() {
        // 1、注册用户发布的动态 DSL 工具（内置工具已由注册中心处理，这里跳过）。
        // 单条坏定义只跳过并告警，不能让 ApplicationRunner 抛异常导致整个服务起不来。
        int toolCount = 0;
        for (McpCapabilityEntity entity : capabilityMapper.selectPublishedByType(CapabilityConstant.TYPE_TOOL)) {
            if (!CapabilityConstant.SOURCE_BUILTIN.equals(entity.getSource())) {
                if (registerSafely(entity)) {
                    toolCount++;
                }
            }
        }

        // 2、注册全部已发布的 Prompt。
        List<McpCapabilityEntity> prompts = capabilityMapper.selectPublishedByType(CapabilityConstant.TYPE_PROMPT);
        int promptCount = 0;
        for (McpCapabilityEntity entity : prompts) {
            if (registerSafely(entity)) {
                promptCount++;
            }
        }

        // 3、注册全部已发布的 Resource / Skill。
        int resourceCount = 0;
        for (String type : new String[]{CapabilityConstant.TYPE_RESOURCE, CapabilityConstant.TYPE_SKILL}) {
            for (McpCapabilityEntity entity : capabilityMapper.selectPublishedByType(type)) {
                if (registerSafely(entity)) {
                    resourceCount++;
                }
            }
        }

        // 4、一次性广播三类列表变更。
        mcpSyncServer.notifyToolsListChanged();
        mcpSyncServer.notifyPromptsListChanged();
        mcpSyncServer.notifyResourcesListChanged();
        logger.info("MCP 动态能力注册完成：Tool {} 个，Prompt {} 个，Resource/Skill {} 个",
                toolCount, promptCount, resourceCount);
    }

    /**
     * 注册单个能力，失败只告警不阻断启动。
     *
     * @param entity 已发布的能力实体
     * @return true 表示注册成功
     */
    private boolean registerSafely(McpCapabilityEntity entity) {
        try {
            registerCapability(entity);
            return true;
        } catch (Exception exception) {
            logger.warn("MCP 能力注册失败，已跳过：code={}，原因={}",
                    entity.getCapabilityCode(), exception.getMessage());
            return false;
        }
    }

    /**
     * 发布/下线后调用：先让本实例生效，再通过 Redis 广播让其它实例同步。
     *
     * <p>必须在事务提交之后调用，否则回滚时会把未落库的能力注册进来。</p>
     *
     * @param capabilityId 能力ID
     */
    public void publishChange(Long capabilityId) {
        applyLocalChange(capabilityId);
        try {
            stringRedisTemplate.convertAndSend(CHANGE_CHANNEL, INSTANCE_ID + "|" + capabilityId);
        } catch (Exception exception) {
            // shortcut: 广播失败时只保证本实例生效，其它实例要等重启或下次变更才同步。
            logger.warn("能力变更广播失败，其它实例可能不同步：capabilityId={}，原因={}",
                    capabilityId, exception.getMessage());
        }
    }

    /**
     * 收到其它实例的变更广播后同步本实例：按 ID 重读数据库，已发布则注册，否则注销。
     *
     * @param message 广播消息
     * @param pattern 订阅的频道模式（未使用）
     */
    @Override
    public void onMessage(Message message, byte[] pattern) {
        try {
            String body = new String(message.getBody(), StandardCharsets.UTF_8).trim();
            int split = body.indexOf('|');
            if (split <= 0 || INSTANCE_ID.equals(body.substring(0, split))) {
                return;
            }
            applyLocalChange(Long.valueOf(body.substring(split + 1)));
        } catch (Exception exception) {
            logger.warn("处理能力变更广播失败：{}", exception.getMessage());
        }
    }

    /**
     * 按能力 ID 重读数据库并同步本实例的内存注册表。
     *
     * @param capabilityId 能力ID
     */
    private void applyLocalChange(Long capabilityId) {
        McpCapabilityEntity entity = capabilityMapper.selectById(capabilityId);
        if (entity == null) {
            return;
        }
        if (CapabilityConstant.LIFECYCLE_PUBLISHED.equals(entity.getLifecycle())) {
            registerCapability(entity);
        } else {
            unregisterCapability(entity);
        }
        notifyCapabilityChanged(entity.getCapabilityType());
    }

    /**
     * 运行时注册单个能力。
     *
     * @param entity 已发布的能力实体
     */
    private void registerCapability(McpCapabilityEntity entity) {
        if (CapabilityConstant.TYPE_TOOL.equals(entity.getCapabilityType())) {
            registerTool(entity);
        } else if (CapabilityConstant.TYPE_PROMPT.equals(entity.getCapabilityType())) {
            registerPrompt(entity);
        } else if (CapabilityConstant.TYPE_RESOURCE.equals(entity.getCapabilityType())
                || CapabilityConstant.TYPE_SKILL.equals(entity.getCapabilityType())) {
            registerResource(entity);
        }
    }

    /**
     * 运行时注销单个能力。
     *
     * @param entity 已下线的能力实体
     */
    private void unregisterCapability(McpCapabilityEntity entity) {
        if (CapabilityConstant.TYPE_TOOL.equals(entity.getCapabilityType())) {
            mcpSyncServer.removeTool(entity.getCapabilityCode());
        } else if (CapabilityConstant.TYPE_PROMPT.equals(entity.getCapabilityType())) {
            mcpSyncServer.removePrompt(entity.getCapabilityCode());
        } else if (CapabilityConstant.TYPE_RESOURCE.equals(entity.getCapabilityType())
                || CapabilityConstant.TYPE_SKILL.equals(entity.getCapabilityType())) {
            mcpSyncServer.removeResource(
                    McpCapabilityListService.resourceUri(entity.getCapabilityType(), entity.getCapabilityCode()));
        }
    }

    /**
     * 广播某类型能力列表变更通知，让客户端重拉对应列表。
     *
     * @param capabilityType 能力类型
     */
    private void notifyCapabilityChanged(String capabilityType) {
        if (CapabilityConstant.TYPE_TOOL.equals(capabilityType)) {
            mcpSyncServer.notifyToolsListChanged();
        } else if (CapabilityConstant.TYPE_PROMPT.equals(capabilityType)) {
            mcpSyncServer.notifyPromptsListChanged();
        } else if (CapabilityConstant.TYPE_RESOURCE.equals(capabilityType)
                || CapabilityConstant.TYPE_SKILL.equals(capabilityType)) {
            mcpSyncServer.notifyResourcesListChanged();
        }
    }

    /**
     * 注册单个动态工具，handler 内统一走调用服务鉴权与 DSL 执行。
     *
     * @param entity 工具能力实体
     */
    private void registerTool(McpCapabilityEntity entity) {
        String code = entity.getCapabilityCode();
        mcpSyncServer.addTool(McpServerFeatures.SyncToolSpecification.builder()
                .tool(capabilityListService.toTool(entity))
                .callHandler((exchange, callRequest) -> capabilityCallService.call(code, token(exchange),
                        callRequest.arguments()))
                .build());
    }

    /**
     * 注册单个 Prompt，handler 内统一走调用服务鉴权与渲染。
     *
     * @param entity Prompt 能力实体
     */
    private void registerPrompt(McpCapabilityEntity entity) {
        String code = entity.getCapabilityCode();
        mcpSyncServer.addPrompt(new McpServerFeatures.SyncPromptSpecification(
                capabilityListService.toPrompt(entity),
                (exchange, request) -> capabilityCallService.getPrompt(code, token(exchange), request.arguments())));
    }

    /**
     * 注册单个资源，RESOURCE 与 SKILL 都以资源形式下发。
     *
     * @param entity 资源或技能能力实体
     */
    private void registerResource(McpCapabilityEntity entity) {
        String type = entity.getCapabilityType();
        String code = entity.getCapabilityCode();
        mcpSyncServer.addResource(new McpServerFeatures.SyncResourceSpecification(
                capabilityListService.toResource(entity),
                (exchange, request) -> capabilityCallService.readResource(type, code, token(exchange))));
    }

    /**
     * 把一个内置工具处理器构造成 SDK 的 tool spec。
     *
     * @param handler 内置工具处理器
     * @return 工具定义
     */
    private McpServerFeatures.SyncToolSpecification buildToolSpec(BuiltinToolHandler handler) {
        // 1、工具定义：名字/说明/入参 schema。
        McpSchema.Tool tool = McpSchema.Tool.builder()
                .name(handler.capabilityCode())
                .description(handler.description())
                .inputSchema(readSchema(handler))
                .build();

        // 2、handler 内从 transport context 取 Token，再走调用服务（解析 Token → 校验可见性 → 执行）。
        return McpServerFeatures.SyncToolSpecification.builder()
                .tool(tool)
                .callHandler((exchange, callRequest) -> capabilityCallService.call(handler.capabilityCode(),
                        token(exchange), callRequest.arguments()))
                .build();
    }

    /**
     * 从 transport context 取当前请求的 Token 明文。
     *
     * @param exchange SDK 交换对象
     * @return Token 明文，缺失时为 null
     */
    private String token(McpSyncServerExchange exchange) {
        return (String) exchange.transportContext().get(McpContextKeys.TOKEN);
    }

    /**
     * 解析内置工具声明的入参 schema 文本。
     *
     * @param handler 内置工具处理器
     * @return JSON Schema 对象
     */
    private McpSchema.JsonSchema readSchema(BuiltinToolHandler handler) {
        try {
            JsonNode node = objectMapper.readTree(handler.inputSchema());
            return objectMapper.convertValue(node, McpSchema.JsonSchema.class);
        } catch (Exception e) {
            throw new IllegalStateException("内置工具入参 schema 解析失败：" + handler.capabilityCode(), e);
        }
    }
}
