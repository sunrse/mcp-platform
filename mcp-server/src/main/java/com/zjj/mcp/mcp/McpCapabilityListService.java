package com.zjj.mcp.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zjj.mcp.capability.constant.CapabilityConstant;
import com.zjj.mcp.capability.entity.McpCapabilityEntity;
import com.zjj.mcp.capability.mapper.McpCapabilityMapper;
import com.zjj.mcp.capability.service.CapabilityVisibilityService;
import com.zjj.mcp.token.entity.McpUserTokenEntity;
import io.modelcontextprotocol.spec.McpSchema;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * MCP 可见能力列表服务。
 *
 * <p>列表的可见性唯一入口是 {@link CapabilityVisibilityService}，本类只负责把可见能力编码映射成
 * MCP 协议元素（Tool/Prompt/Resource），供 adapter 拦截各 list 请求时返回。</p>
 *
 * @author zhoucx 2026/12/05
 */
@Component
public class McpCapabilityListService {

    private static final Logger logger = LoggerFactory.getLogger(McpCapabilityListService.class);

    /** RESOURCE 类型下发时用的 URI 前缀 */
    public static final String RESOURCE_URI_PREFIX = "resource://";

    /** SKILL 类型下发时用的 URI 前缀 */
    public static final String SKILL_URI_PREFIX = "skill://";

    /** 无法判断类型时的默认内容类型 */
    private static final String DEFAULT_MIME_TYPE = "application/octet-stream";

    @Autowired
    private McpCapabilityMapper capabilityMapper;

    @Autowired
    private CapabilityVisibilityService visibilityService;

    @Autowired
    @Qualifier("mcpServerObjectMapper")
    private ObjectMapper objectMapper;

    /**
     * 计算某个 Token 可见的工具列表。
     *
     * @param token 已通过校验的 Token 实体
     * @return 可见工具列表
     */
    public List<McpSchema.Tool> visibleTools(McpUserTokenEntity token) {
        List<McpSchema.Tool> tools = new ArrayList<McpSchema.Tool>();
        addConverted(tools, visibleEntities(CapabilityConstant.TYPE_TOOL, token), this::toTool);
        return tools;
    }

    /**
     * 计算某个 Token 可见的 Prompt 列表。
     *
     * @param token 已通过校验的 Token 实体
     * @return 可见 Prompt 列表
     */
    public List<McpSchema.Prompt> visiblePrompts(McpUserTokenEntity token) {
        List<McpSchema.Prompt> prompts = new ArrayList<McpSchema.Prompt>();
        addConverted(prompts, visibleEntities(CapabilityConstant.TYPE_PROMPT, token), this::toPrompt);
        return prompts;
    }

    /**
     * 计算某个 Token 可见的资源列表，包含 RESOURCE 与 SKILL 两类。
     *
     * @param token 已通过校验的 Token 实体
     * @return 可见资源列表
     */
    public List<McpSchema.Resource> visibleResources(McpUserTokenEntity token) {
        List<McpSchema.Resource> resources = new ArrayList<McpSchema.Resource>();
        addConverted(resources, visibleEntities(CapabilityConstant.TYPE_RESOURCE, token), this::toResource);
        addConverted(resources, visibleEntities(CapabilityConstant.TYPE_SKILL, token), this::toResource);
        return resources;
    }

    /**
     * 逐条转换为 MCP 协议元素，单条定义坏掉只跳过并告警，不影响整个列表返回。
     *
     * <p>坏定义（JSON 解析失败、schema 转换失败）不能拖垮 tools/list —— 否则坏数据只是从「启动失败」
     * 变成「列表失败」，更隐蔽。这里兜底跳过，坏能力不出现、服务不挂。</p>
     *
     * @param target    目标列表
     * @param entities  可见能力实体
     * @param converter 单个实体的转换函数
     * @param <T>       协议元素类型
     */
    private <T> void addConverted(List<T> target, List<McpCapabilityEntity> entities,
                                  Function<McpCapabilityEntity, T> converter) {
        for (McpCapabilityEntity entity : entities) {
            try {
                target.add(converter.apply(entity));
            } catch (Exception exception) {
                logger.warn("跳过无法下发的 {} 能力 {}：{}", entity.getCapabilityType(),
                        entity.getCapabilityCode(), exception.getMessage());
            }
        }
    }

    /**
     * 把能力实体转换成 MCP 工具定义，取定义里的 inputSchema。
     *
     * @param entity 能力实体
     * @return MCP 工具定义
     */
    public McpSchema.Tool toTool(McpCapabilityEntity entity) {
        JsonNode inputSchema = readDefinition(entity).path("inputSchema");
        McpSchema.JsonSchema schema = objectMapper.convertValue(inputSchema, McpSchema.JsonSchema.class);
        return McpSchema.Tool.builder()
                .name(entity.getCapabilityCode())
                .description(entity.getDescription())
                .inputSchema(schema)
                .build();
    }

    /**
     * 把能力实体转换成 MCP Prompt 定义，参数取自定义里的 argumentsSchema。
     *
     * @param entity 能力实体
     * @return MCP Prompt 定义
     */
    public McpSchema.Prompt toPrompt(McpCapabilityEntity entity) {
        return new McpSchema.Prompt(entity.getCapabilityCode(), entity.getDescription(),
                toPromptArguments(readDefinition(entity)));
    }

    /**
     * 把能力实体转换成 MCP 资源定义（RESOURCE 与 SKILL 共用）。
     *
     * @param entity 能力实体
     * @return MCP 资源定义
     */
    public McpSchema.Resource toResource(McpCapabilityEntity entity) {
        JsonNode definition = readDefinition(entity);
        String mimeType = definition.path("mimeType").asText();
        return McpSchema.Resource.builder()
                .uri(resourceUri(entity.getCapabilityType(), entity.getCapabilityCode()))
                .name(entity.getCapabilityCode())
                .description(entity.getDescription())
                .mimeType(mimeType.isEmpty() ? DEFAULT_MIME_TYPE : mimeType)
                .build();
    }

    /**
     * 生成能力对应的资源 URI。
     *
     * @param capabilityType 能力类型：RESOURCE 或 SKILL
     * @param capabilityCode 能力编码
     * @return 资源 URI
     */
    public static String resourceUri(String capabilityType, String capabilityCode) {
        String prefix = CapabilityConstant.TYPE_SKILL.equals(capabilityType) ? SKILL_URI_PREFIX : RESOURCE_URI_PREFIX;
        return prefix + capabilityCode;
    }

    /**
     * 取某类型下该 Token 可见的已发布能力。
     *
     * @param capabilityType 能力类型
     * @param token          已通过校验的 Token 实体
     * @return 可见能力实体列表
     */
    private List<McpCapabilityEntity> visibleEntities(String capabilityType, McpUserTokenEntity token) {
        Set<String> visibleCodes = visibilityService.visibleCodes(capabilityType, token);
        List<McpCapabilityEntity> result = new ArrayList<McpCapabilityEntity>();
        for (McpCapabilityEntity entity : capabilityMapper.selectPublishedByType(capabilityType)) {
            if (visibleCodes.contains(entity.getCapabilityCode())) {
                result.add(entity);
            }
        }
        return result;
    }

    /**
     * 从定义里的 argumentsSchema 解析 Prompt 参数列表。
     *
     * @param definition 能力定义根节点
     * @return Prompt 参数列表
     */
    private List<McpSchema.PromptArgument> toPromptArguments(JsonNode definition) {
        // 1、取 properties 与 required。
        JsonNode schema = definition.path("argumentsSchema");
        Set<String> required = new HashSet<String>();
        for (JsonNode node : schema.path("required")) {
            required.add(node.asText());
        }

        // 2、逐个属性生成参数定义。
        List<McpSchema.PromptArgument> arguments = new ArrayList<McpSchema.PromptArgument>();
        Iterator<Map.Entry<String, JsonNode>> fields = schema.path("properties").fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> field = fields.next();
            String description = field.getValue().path("description").asText();
            arguments.add(new McpSchema.PromptArgument(field.getKey(),
                    description.isEmpty() ? null : description, required.contains(field.getKey())));
        }
        return arguments;
    }

    /**
     * 解析能力定义 JSON，解析失败时抛运行时异常（定义在保存/发布时已静态校验，这里属于兜底）。
     *
     * @param entity 能力实体
     * @return 定义根节点
     */
    private JsonNode readDefinition(McpCapabilityEntity entity) {
        try {
            return objectMapper.readTree(entity.getDefinition());
        } catch (Exception e) {
            throw new IllegalStateException("能力定义解析失败：" + entity.getCapabilityCode(), e);
        }
    }
}
