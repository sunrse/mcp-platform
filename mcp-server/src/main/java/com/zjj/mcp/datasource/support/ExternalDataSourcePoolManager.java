package com.zjj.mcp.datasource.support;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import com.zjj.mcp.datasource.entity.McpDataSourceEntity;
import com.zjj.mcp.datasource.mapper.McpDataSourceMapper;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 外部数据源连接池管理器。
 *
 * <p>按数据源编码缓存 Hikari 连接池，避免每次查询都重建连接。数据源配置变更后需调用 {@link #evictPool}。</p>
 *
 * @author zhoucx 2026/12/05
 */
@Component
public class ExternalDataSourcePoolManager implements MessageListener {

    private static final Logger logger = LoggerFactory.getLogger(ExternalDataSourcePoolManager.class);

    /** 数据源变更广播频道，多实例共用：任一实例改配置/下线/删除后，其它实例据此清掉旧连接池 */
    public static final String CHANGE_CHANNEL = "mcp:datasource:changed";

    /** 本实例标识：消息里带上它，接收端跳过自己发的消息 */
    private static final String INSTANCE_ID = UUID.randomUUID().toString();

    @Autowired
    private McpDataSourceMapper dataSourceMapper;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private DataSourcePasswordCodec passwordCodec;

    @Autowired
    private ObjectMapper objectMapper;

    @Value("${mcp.platform.external-datasource.pool-max-size:5}")
    private int poolMaxSize;

    private final Map<String, HikariDataSource> poolMap = new ConcurrentHashMap<String, HikariDataSource>();

    /**
     * 获取已发布数据源对应的连接池。
     *
     * <p>绝大多数调用命中缓存，先无锁读一次避免所有数据源共用同一把锁；未命中才进锁建池，
     * 数据源是否已发布只在建池时校验一次（配置变更时由 {@link #evictPool} 清掉旧池）。</p>
     *
     * @param datasourceKey 数据源编码
     * @return Hikari 数据源连接池
     */
    public HikariDataSource getPool(String datasourceKey) {
        // 1、先无锁读缓存，命中即返回。
        HikariDataSource cached = poolMap.get(datasourceKey);
        if (cached != null && !cached.isClosed()) {
            return cached;
        }

        // 2、未命中才进锁建池，进锁后再查一次防止并发重复建。
        synchronized (this) {
            HikariDataSource again = poolMap.get(datasourceKey);
            if (again != null && !again.isClosed()) {
                return again;
            }
            McpDataSourceEntity entity = requirePublishedDataSource(datasourceKey);
            HikariDataSource newPool = buildPool(entity);
            poolMap.put(datasourceKey, newPool);
            return newPool;
        }
    }

    /**
     * 取已发布的数据源，不存在或未发布时抛异常。
     *
     * @param datasourceKey 数据源编码
     * @return 数据源实体
     */
    private McpDataSourceEntity requirePublishedDataSource(String datasourceKey) {
        McpDataSourceEntity entity = dataSourceMapper.selectByKey(datasourceKey);
        if (entity == null) {
            throw new IllegalArgumentException("数据源不存在：" + datasourceKey);
        }
        if (!"PUBLISHED".equals(entity.getLifecycle())) {
            throw new IllegalArgumentException("数据源未发布：" + datasourceKey);
        }
        return entity;
    }

    /**
     * 删除指定数据源的旧连接池。
     *
     * @param datasourceKey 数据源编码
     */
    public synchronized void evictPool(String datasourceKey) {
        HikariDataSource dataSource = poolMap.remove(datasourceKey);
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
        }
    }

    /**
     * 数据源变更后调用：先清本实例连接池，再通过 Redis 广播让其它实例同步清理。
     *
     * @param datasourceKey 数据源编码
     */
    public void evictPoolAndBroadcast(String datasourceKey) {
        evictPool(datasourceKey);
        try {
            stringRedisTemplate.convertAndSend(CHANGE_CHANNEL, INSTANCE_ID + "|" + datasourceKey);
        } catch (Exception exception) {
            // shortcut: 广播失败只保证本实例清池，其它实例要等重启或下次变更才同步。
            logger.warn("数据源变更广播失败，其它实例可能仍用旧连接池：key={}，原因={}",
                    datasourceKey, exception.getMessage());
        }
    }

    /**
     * 收到其它实例的数据源变更广播后清掉本实例对应连接池。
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
            evictPool(body.substring(split + 1));
        } catch (Exception exception) {
            logger.warn("处理数据源变更广播失败：{}", exception.getMessage());
        }
    }

    /**
     * 根据数据源配置创建连接池。
     *
     * @param entity 数据源实体
     * @return Hikari 数据源连接池
     */
    private HikariDataSource buildPool(McpDataSourceEntity entity) {
        HikariConfig config = new HikariConfig();
        config.setPoolName("McpExternalDataSource-" + entity.getDatasourceKey());
        config.setDriverClassName("com.mysql.cj.jdbc.Driver");
        config.setJdbcUrl(entity.getJdbcUrl());
        config.setUsername(entity.getUsername());
        config.setPassword(passwordCodec.decrypt(entity.getPasswordEncrypted()));
        config.setMaximumPoolSize(Math.max(1, poolMaxSize));
        config.setMinimumIdle(0);
        config.setConnectionTimeout(10000L);
        config.setValidationTimeout(3000L);
        config.setIdleTimeout(600000L);
        config.setMaxLifetime(1800000L);
        applyExtraProperties(config, entity.getExtraJdbcProps());
        return new HikariDataSource(config);
    }

    /**
     * 把 JSON 格式的额外 JDBC 参数写入连接池配置。
     *
     * @param config         Hikari 连接池配置
     * @param extraJdbcProps 额外 JDBC 参数 JSON
     */
    private void applyExtraProperties(HikariConfig config, String extraJdbcProps) {
        if (extraJdbcProps == null || extraJdbcProps.trim().isEmpty()) {
            return;
        }
        Map<String, Object> propertyMap;
        try {
            propertyMap = objectMapper.readValue(extraJdbcProps, new TypeReference<Map<String, Object>>() {
            });
        } catch (Exception exception) {
            throw new IllegalArgumentException("额外 JDBC 参数格式错误", exception);
        }
        for (Map.Entry<String, Object> entry : propertyMap.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null) {
                config.addDataSourceProperty(entry.getKey(), String.valueOf(entry.getValue()));
            }
        }
    }

    /**
     * 应用关闭时释放全部外部数据源连接池。
     */
    @PreDestroy
    public synchronized void shutdown() {
        for (HikariDataSource dataSource : poolMap.values()) {
            if (dataSource != null && !dataSource.isClosed()) {
                dataSource.close();
            }
        }
        poolMap.clear();
    }
}
