package com.zjj.mcp.storage;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.net.URI;

/**
 * S3 客户端配置。
 *
 * <p>endpoint 非空时按 MinIO 方式访问（自定义端点 + path style），否则走 AWS 默认端点。
 * 凭证优先取配置里的静态 AK/SK，未配置时回退到默认凭证链（环境变量 / 实例角色）。</p>
 *
 * @author zhoucx 2026/12/05
 */
@Configuration
public class S3StorageConfig {

    /**
     * S3 同步客户端。
     *
     * @param properties 存储配置
     * @return S3 客户端
     */
    @Bean
    public S3Client s3Client(StorageProperties properties) {
        return S3Client.builder()
                .region(resolveRegion(properties))
                .credentialsProvider(resolveCredentials(properties))
                .endpointOverride(resolveEndpoint(properties))
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(properties.getEndpoint() != null && !properties.getEndpoint().isEmpty())
                        .build())
                .build();
    }

    /**
     * 预签名生成器，用于签发短时效只读 URL。
     *
     * @param properties 存储配置
     * @return 预签名生成器
     */
    @Bean
    public S3Presigner s3Presigner(StorageProperties properties) {
        return S3Presigner.builder()
                .region(resolveRegion(properties))
                .credentialsProvider(resolveCredentials(properties))
                .endpointOverride(resolveEndpoint(properties))
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(properties.getEndpoint() != null && !properties.getEndpoint().isEmpty())
                        .build())
                .build();
    }

    /**
     * 解析区域，为空时兜底 us-east-1。
     *
     * @param properties 存储配置
     * @return 区域
     */
    private Region resolveRegion(StorageProperties properties) {
        String region = properties.getRegion();
        if (region == null || region.trim().isEmpty()) {
            return Region.US_EAST_1;
        }
        return Region.of(region.trim());
    }

    /**
     * 解析自定义端点，为空时返回 null 表示走 AWS 默认端点。
     *
     * @param properties 存储配置
     * @return 端点 URI，未配置时返回 null
     */
    private URI resolveEndpoint(StorageProperties properties) {
        String endpoint = properties.getEndpoint();
        if (endpoint == null || endpoint.trim().isEmpty()) {
            return null;
        }
        return URI.create(endpoint.trim());
    }

    /**
     * 解析凭证：配置了 AK/SK 用静态凭证，否则用默认凭证链。
     *
     * @param properties 存储配置
     * @return 凭证提供者
     */
    private AwsCredentialsProvider resolveCredentials(StorageProperties properties) {
        String accessKey = properties.getAccessKey();
        String secretKey = properties.getSecretKey();
        if (accessKey != null && !accessKey.trim().isEmpty() && secretKey != null && !secretKey.trim().isEmpty()) {
            return StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey.trim(), secretKey.trim()));
        }
        return DefaultCredentialsProvider.create();
    }
}
