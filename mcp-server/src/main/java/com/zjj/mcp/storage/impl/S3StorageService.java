package com.zjj.mcp.storage.impl;

import com.zjj.mcp.common.apires.CommonErrorCode;
import com.zjj.mcp.common.exception.BusinessException;
import com.zjj.mcp.storage.StorageProperties;
import com.zjj.mcp.storage.StorageService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

/**
 * 基于 AWS SDK v2 的 S3 对象存储实现，兼容 MinIO。
 *
 * @author zhoucx 2026/12/05
 */
@Service
public class S3StorageService implements StorageService {

    @Autowired
    private S3Client s3Client;

    @Autowired
    private S3Presigner s3Presigner;

    @Autowired
    private StorageProperties properties;

    /**
     * 上传文件，返回对象键。
     *
     * @param ownerId     上传者用户ID
     * @param inputStream 文件内容流
     * @param contentType 内容类型
     * @param fileName    原始文件名，用于保留扩展名
     * @return 对象键 objectKey
     */
    @Override
    public String upload(Long ownerId, InputStream inputStream, String contentType, String fileName) {
        // 1、确认存储已配置。
        String bucket = requireBucket();

        // 2、生成对象键：属主ID前缀 + 随机键 + 原扩展名，不暴露原始文件名；属主前缀供预览时校验归属。
        String objectKey = ownerId + "/" + UUID.randomUUID().toString().replace("-", "") + resolveExtension(fileName);

        // shortcut: 一次性读入内存再上传，Skill 文件按教学场景预期不会很大；若支持大文件再改为分片/流式上传。
        try {
            byte[] bytes = inputStream.readAllBytes();
            s3Client.putObject(PutObjectRequest.builder()
                    .bucket(bucket)
                    .key(objectKey)
                    .contentType(contentType == null ? "application/octet-stream" : contentType)
                    .build(), RequestBody.fromBytes(bytes));
            return objectKey;
        } catch (Exception exception) {
            throw new BusinessException(CommonErrorCode.SYSTEM_ERROR.getCode(), "文件上传失败：" + exception.getMessage());
        }
    }

    /**
     * 生成短时效的只读预签名 URL。
     *
     * @param objectKey 对象键
     * @return 预签名 URL
     */
    @Override
    public String presignGetUrl(String objectKey) {
        // 1、确认存储已配置。
        String bucket = requireBucket();

        // 2、按配置的有效期签发只读 URL（有效期默认 5 分钟）。
        int expireSeconds = properties.getPresignExpireSeconds() <= 0 ? 300 : properties.getPresignExpireSeconds();
        GetObjectRequest getObjectRequest = GetObjectRequest.builder().bucket(bucket).key(objectKey).build();
        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                .signatureDuration(Duration.ofSeconds(expireSeconds))
                .getObjectRequest(getObjectRequest)
                .build();
        return s3Presigner.presignGetObject(presignRequest).url().toString();
    }

    /**
     * 读取对象正文为文本，供后台 Markdown 预览使用。
     *
     * @param objectKey 对象键
     * @param maxBytes  最多读取的字节数，超出则截断
     * @return 文本内容
     */
    @Override
    public String readText(String objectKey, int maxBytes) {
        // 1、确认存储已配置。
        String bucket = requireBucket();

        // 2、按上限读取字节并转为 UTF-8 文本；截断只影响预览，不影响存储内容。
        try (ResponseInputStream<GetObjectResponse> object = s3Client.getObject(
                GetObjectRequest.builder().bucket(bucket).key(objectKey).build())) {
            return new String(object.readNBytes(maxBytes), StandardCharsets.UTF_8);
        } catch (Exception exception) {
            throw new BusinessException(CommonErrorCode.SYSTEM_ERROR.getCode(), "文件读取失败：" + exception.getMessage());
        }
    }

    /**
     * 校验存储桶已配置。
     *
     * @return 存储桶名称
     */
    private String requireBucket() {
        String bucket = properties.getBucket();
        if (bucket == null || bucket.trim().isEmpty()) {
            throw new BusinessException(CommonErrorCode.SYSTEM_ERROR.getCode(), "对象存储未配置（mcp.platform.storage.s3.bucket）");
        }
        return bucket.trim();
    }

    /**
     * 取文件名扩展名（含点），无扩展名时返回空串。
     *
     * @param fileName 原始文件名
     * @return 扩展名
     */
    private String resolveExtension(String fileName) {
        if (fileName == null) {
            return "";
        }
        int index = fileName.lastIndexOf('.');
        if (index < 0 || index == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(index);
    }
}
