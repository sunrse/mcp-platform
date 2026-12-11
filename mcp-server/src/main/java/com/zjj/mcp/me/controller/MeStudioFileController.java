package com.zjj.mcp.me.controller;

import com.zjj.mcp.common.apires.ApiResponse;
import com.zjj.mcp.common.apires.CommonErrorCode;
import com.zjj.mcp.common.exception.BusinessException;
import com.zjj.mcp.security.LoginUserContext;
import com.zjj.mcp.storage.StorageService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * 创作空间的文件上传与预览接口。
 *
 * <p>只要求登录、不需要后台权限点。Skill/Resource 的正文存对象存储，
 * 能力定义里只保留 {@code objectKey}；预览走本接口由后端读回文本，
 * 不把对象存储地址暴露给浏览器。</p>
 *
 * @author zhoucx 2026/12/05
 */
@RestController
@RequestMapping("/api/me/studio/files")
public class MeStudioFileController {

    /** 单文件大小上限，与 application.yml 的 multipart 限制保持一致 */
    private static final long MAX_UPLOAD_BYTES = 5L * 1024 * 1024;

    /** 预览最多读取的字节数，超出截断 */
    private static final int MAX_PREVIEW_BYTES = 256 * 1024;

    @Autowired
    private StorageService storageService;

    /**
     * 上传文件到对象存储，返回可写入能力定义的 objectKey。
     *
     * @param file 上传的文件
     * @return objectKey、原始文件名与字节数
     */
    @PostMapping
    public ApiResponse<Map<String, Object>> upload(@RequestParam("file") MultipartFile file) {
        requireLogin();
        if (file == null || file.isEmpty()) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "请选择要上传的文件");
        }
        if (file.getSize() > MAX_UPLOAD_BYTES) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "文件不能超过 5MB");
        }

        try (InputStream inputStream = file.getInputStream()) {
            String objectKey = storageService.upload(LoginUserContext.currentUserId(), inputStream,
                    file.getContentType(), file.getOriginalFilename());
            Map<String, Object> data = new HashMap<String, Object>();
            data.put("objectKey", objectKey);
            data.put("fileName", file.getOriginalFilename());
            data.put("size", file.getSize());
            return ApiResponse.success(data);
        } catch (IOException exception) {
            throw new BusinessException(CommonErrorCode.SYSTEM_ERROR.getCode(), "读取上传文件失败：" + exception.getMessage());
        }
    }

    /**
     * 读取对象正文，供前台 Markdown 预览。
     *
     * <p>objectKey 以属主ID为前缀，这里校验归属，防止越权读取他人文件。</p>
     *
     * @param objectKey 对象键
     * @return 文件文本内容（超长截断）
     */
    @GetMapping("/text")
    public ApiResponse<String> readText(@RequestParam String objectKey) {
        requireLogin();
        if (objectKey == null || objectKey.trim().isEmpty()) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "objectKey 不能为空");
        }
        String safeObjectKey = objectKey.trim();
        if (!safeObjectKey.startsWith(LoginUserContext.currentUserId() + "/")) {
            throw new BusinessException(CommonErrorCode.FORBIDDEN);
        }
        return ApiResponse.success(storageService.readText(safeObjectKey, MAX_PREVIEW_BYTES));
    }

    /**
     * 校验当前请求已登录。
     */
    private void requireLogin() {
        if (LoginUserContext.currentUserId() == null) {
            throw new BusinessException(CommonErrorCode.UNAUTHORIZED);
        }
    }
}
