package com.zjj.mcp.common.health;

import com.zjj.mcp.common.apires.ApiResponse;
import com.zjj.mcp.storage.StorageProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 健康检查接口：探测 MySQL、Redis、S3 依赖，任一不可用即返回 DOWN。
 *
 * @author zhoucx 2026/12/05
 */
@RestController
@RequestMapping("/api/health")
public class HealthController {

    private static final Logger logger = LoggerFactory.getLogger(HealthController.class);

    @Autowired
    private DataSource dataSource;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private S3Client s3Client;

    @Autowired
    private StorageProperties storageProperties;

    /**
     * 查询服务运行状态。
     *
     * <p>DOWN 时返回 HTTP 503，供 K8s 探针按状态码摘除实例；UP 返回 200。</p>
     *
     * @return 各依赖的探测结果与总状态
     */
    @GetMapping
    public ResponseEntity<ApiResponse<Map<String, String>>> health() {
        Map<String, String> data = new LinkedHashMap<String, String>();
        data.put("application", "mcp-platform");
        // 用 & 而非 &&：三项都要探测并记录，不因前一项失败就跳过后面。
        boolean up = checkMysql(data) & checkRedis(data) & checkS3(data);
        data.put("status", up ? "UP" : "DOWN");
        ApiResponse<Map<String, String>> body = ApiResponse.success(data);
        return up ? ResponseEntity.ok(body)
                : ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(body);
    }

    /**
     * 探测 MySQL 连接是否可用。
     *
     * @param data 结果明细
     * @return true 表示可用
     */
    private boolean checkMysql(Map<String, String> data) {
        try (Connection connection = dataSource.getConnection()) {
            boolean up = connection.isValid(2);
            data.put("mysql", up ? "UP" : "DOWN");
            return up;
        } catch (Exception exception) {
            logger.warn("健康检查：MySQL 不可用：{}", exception.getMessage());
            data.put("mysql", "DOWN");
            return false;
        }
    }

    /**
     * 探测 Redis 是否可用。
     *
     * @param data 结果明细
     * @return true 表示可用
     */
    private boolean checkRedis(Map<String, String> data) {
        try {
            String pong = stringRedisTemplate.execute((RedisCallback<String>) connection -> connection.ping());
            boolean up = "PONG".equalsIgnoreCase(pong);
            data.put("redis", up ? "UP" : "DOWN");
            return up;
        } catch (Exception exception) {
            logger.warn("健康检查：Redis 不可用：{}", exception.getMessage());
            data.put("redis", "DOWN");
            return false;
        }
    }

    /**
     * 探测 S3 存储桶是否可访问；未配置存储时返回 UNCONFIGURED 且不算失败。
     *
     * @param data 结果明细
     * @return true 表示可用或未配置
     */
    private boolean checkS3(Map<String, String> data) {
        String bucket = storageProperties.getBucket();
        if (bucket == null || bucket.trim().isEmpty()) {
            data.put("s3", "UNCONFIGURED");
            return true;
        }
        try {
            s3Client.headBucket(HeadBucketRequest.builder().bucket(bucket.trim()).build());
            data.put("s3", "UP");
            return true;
        } catch (Exception exception) {
            logger.warn("健康检查：S3 不可用：{}", exception.getMessage());
            data.put("s3", "DOWN");
            return false;
        }
    }
}
