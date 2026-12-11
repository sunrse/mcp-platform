package com.zjj.mcp.audit.support;

import com.zjj.mcp.audit.constant.AuditConstant;
import com.zjj.mcp.audit.entity.McpAuditLogEntity;
import com.zjj.mcp.audit.service.AuditService;
import com.zjj.mcp.common.apires.ApiResponse;
import com.zjj.mcp.common.apires.CommonErrorCode;
import com.zjj.mcp.security.LoginUser;
import com.zjj.mcp.security.LoginUserContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

import java.util.Set;

/**
 * 后台操作审计：拦截控制器返回的统一响应，对写操作（POST/PUT/DELETE）记一条 phase=ADMIN 的审计。
 *
 * <p>放在返回体这一层，才能拿到业务状态码——业务异常由全局异常处理器转成失败响应，
 * 拦截器里看不到真实结果。</p>
 *
 * @author zhoucx 2026/12/05
 */
@RestControllerAdvice
public class AdminAuditAdvice implements ResponseBodyAdvice<Object> {

    private static final Logger logger = LoggerFactory.getLogger(AdminAuditAdvice.class);

    /** 需要审计的写操作方法 */
    private static final Set<String> WRITE_METHODS = Set.of("POST", "PUT", "DELETE", "PATCH");

    @Autowired
    private AuditService auditService;

    /**
     * 只处理返回统一响应的接口。
     *
     * @param returnType    方法返回类型
     * @param converterType 消息转换器类型
     * @return true 表示需要进入 beforeBodyWrite
     */
    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        return ApiResponse.class.isAssignableFrom(returnType.getParameterType());
    }

    /**
     * 在响应写入前记一条后台操作审计。
     *
     * @param body                  响应体
     * @param returnType            方法返回类型
     * @param selectedContentType   内容类型
     * @param selectedConverterType 选中的消息转换器
     * @param request               请求
     * @param response              响应
     * @return 原样返回响应体
     */
    @Override
    public Object beforeBodyWrite(Object body, MethodParameter returnType, MediaType selectedContentType,
                                  Class<? extends HttpMessageConverter<?>> selectedConverterType,
                                  ServerHttpRequest request, ServerHttpResponse response) {
        try {
            record(request, body);
        } catch (Exception exception) {
            // 审计失败不影响业务响应。
            logger.warn("后台操作审计写入失败：{}", exception.getMessage());
        }
        return body;
    }

    /**
     * 记录一次后台写操作审计：只记 /api/** 下的写操作，读请求量大且无审计价值。
     *
     * @param request 请求
     * @param body    响应体
     */
    private void record(ServerHttpRequest request, Object body) {
        String path = request.getURI().getPath();
        String method = request.getMethod().name();
        if (!path.startsWith("/api/") || path.startsWith("/api/auth/") || !WRITE_METHODS.contains(method)) {
            return;
        }

        ApiResponse<?> apiResponse = body instanceof ApiResponse ? (ApiResponse<?>) body : null;
        McpAuditLogEntity entity = new McpAuditLogEntity();
        entity.setPhase(AuditConstant.PHASE_ADMIN);
        entity.setAction(method);
        entity.setRequestParams(method + " " + path);

        LoginUser loginUser = LoginUserContext.get();
        if (loginUser != null) {
            entity.setUserId(loginUser.getUserId());
            entity.setUserName(loginUser.getUsername());
        }

        boolean success = apiResponse != null && CommonErrorCode.SUCCESS.getCode().equals(apiResponse.getCode());
        entity.setStatus(success ? AuditConstant.STATUS_SUCCESS : AuditConstant.STATUS_FAILED);
        if (!success && apiResponse != null) {
            entity.setErrorCode(String.valueOf(apiResponse.getCode()));
            entity.setErrorMessage(apiResponse.getMessage());
        }
        auditService.record(entity);
    }
}
