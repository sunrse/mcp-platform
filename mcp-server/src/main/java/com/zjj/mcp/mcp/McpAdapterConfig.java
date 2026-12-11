package com.zjj.mcp.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zjj.mcp.datasource.support.ExternalDataSourcePoolManager;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.json.jackson.JacksonMcpJsonMapper;
import io.modelcontextprotocol.server.transport.WebMvcStreamableServerTransportProvider;
import org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerStreamableHttpProperties;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.http.HttpHeaders;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.ServerResponse;

import java.util.HashMap;
import java.util.Map;

/**
 * MCP 薄 adapter 接线配置：覆盖 SDK 的两个自动配置 bean。
 *
 * <p>两个 bean 都是 {@code @ConditionalOnMissingBean}，业务侧定义后自动配置会退让：
 * transport provider 用于把请求头里的 Token 放进 transport context；router function 用于接管 {@code /mcp} 路由。</p>
 *
 * @author zhoucx 2026/12/05
 */
@Configuration
public class McpAdapterConfig {

    /**
     * 覆盖 SDK 默认的 transport provider：默认的 contextExtractor 返回空，读不到 Token，
     * 这里改成从 {@code Authorization: Bearer} 请求头取 Token。
     *
     * @param objectMapper MCP 服务端专用 ObjectMapper
     * @param properties   streamable http 配置
     * @return transport provider
     */
    @Bean
    WebMvcStreamableServerTransportProvider webMvcStreamableServerTransportProvider(
            @Qualifier("mcpServerObjectMapper") ObjectMapper objectMapper,
            McpServerStreamableHttpProperties properties) {
        return WebMvcStreamableServerTransportProvider.builder()
                .jsonMapper(new JacksonMcpJsonMapper(objectMapper))
                .mcpEndpoint(properties.getMcpEndpoint())
                .keepAliveInterval(properties.getKeepAliveInterval())
                .disallowDelete(properties.isDisallowDelete())
                .contextExtractor(request -> {
                    // 用可变 Map，Token 缺失时值为 null 也允许（Map.of 不允许 null 值）。
                    Map<String, Object> metadata = new HashMap<String, Object>();
                    metadata.put(McpContextKeys.TOKEN,
                            McpGateway.extractBearer(request.headers().firstHeader(HttpHeaders.AUTHORIZATION)));
                    return McpTransportContext.create(metadata);
                })
                .build();
    }

    /**
     * 覆盖 SDK 默认的 router function（bean 名必须是 {@code webMvcStreamableServerRouterFunction}），
     * 让自研 {@link McpGateway} 接管 {@code /mcp} 路由。
     *
     * @param transport transport provider
     * @param gateway   自研网关
     * @return 路由函数
     */
    @Bean
    RouterFunction<ServerResponse> webMvcStreamableServerRouterFunction(
            WebMvcStreamableServerTransportProvider transport, McpGateway gateway) {
        return gateway.routerFunction(transport.getRouterFunction());
    }

    /**
     * Redis 订阅容器：接收其它实例广播的能力变更与数据源变更。
     *
     * @param connectionFactory Redis 连接工厂
     * @param registrar         能力注册器（同时作为监听器）
     * @param poolManager       外部数据源连接池管理器（同时作为监听器）
     * @return 订阅容器
     */
    @Bean
    RedisMessageListenerContainer redisMessageListenerContainer(RedisConnectionFactory connectionFactory,
            McpCapabilityRegistrar registrar, ExternalDataSourcePoolManager poolManager) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        container.addMessageListener(registrar, new ChannelTopic(McpCapabilityRegistrar.CHANGE_CHANNEL));
        container.addMessageListener(poolManager, new ChannelTopic(ExternalDataSourcePoolManager.CHANGE_CHANNEL));
        return container;
    }
}
