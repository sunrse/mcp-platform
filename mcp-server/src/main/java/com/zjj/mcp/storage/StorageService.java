package com.zjj.mcp.storage;

import java.io.InputStream;

/**
 * 对象存储服务。
 *
 * <p>Skill 与 Resource 的文件一律走这里上传，下载统一以短时效预签名 URL 下发，
 * 不把 objectKey 暴露给 MCP 客户端。</p>
 *
 * @author zhoucx 2026/12/05
 */
public interface StorageService {

    /**
     * 上传文件，返回对象键。对象键以属主ID为前缀，便于预览时校验归属。
     *
     * @param ownerId     上传者用户ID
     * @param inputStream 文件内容流
     * @param contentType 内容类型
     * @param fileName    原始文件名，用于保留扩展名
     * @return 对象键 objectKey
     */
    String upload(Long ownerId, InputStream inputStream, String contentType, String fileName);

    /**
     * 生成短时效的只读预签名 URL。
     *
     * @param objectKey 对象键
     * @return 预签名 URL
     */
    String presignGetUrl(String objectKey);

    /**
     * 读取对象正文为文本，供后台 Markdown 预览使用。
     *
     * @param objectKey 对象键
     * @param maxBytes  最多读取的字节数，超出则截断
     * @return 文本内容
     */
    String readText(String objectKey, int maxBytes);
}
