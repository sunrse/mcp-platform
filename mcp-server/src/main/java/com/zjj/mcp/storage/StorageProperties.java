package com.zjj.mcp.storage;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * S3 兼容对象存储的配置项，对应配置文件的 mcp.platform.storage.s3。
 *
 * <p>兼容 MinIO 与云对象存储：endpoint 非空时按 MinIO 方式（自定义端点 + path style）访问，
 * 密钥一律走环境变量，不落代码与配置文件。</p>
 *
 * @author zhoucx 2026/12/05
 */
@Data
@Component
@ConfigurationProperties(prefix = "mcp.platform.storage.s3")
public class StorageProperties {

    /** 自定义服务端点，MinIO 必填；为空表示走 AWS 默认端点 */
    private String endpoint;

    /** 区域，为空时兜底 us-east-1（MinIO 不校验区域） */
    private String region;

    /** 存储桶名称，为空表示未配置存储 */
    private String bucket;

    private String accessKey;

    private String secretKey;

    /** 预签名 URL 有效期（秒），默认 5 分钟 */
    private int presignExpireSeconds = 300;
}
