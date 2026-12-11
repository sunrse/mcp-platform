package com.zjj.mcp.common.exception;

import com.zjj.mcp.common.apires.ApiResponse;
import com.zjj.mcp.common.apires.CommonErrorCode;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 全局异常处理器。
 *
 * <p>系统异常只回传统一文案，不对外暴露堆栈与原始 SQL 等信息，排障靠 traceId 查日志。</p>
 *
 * @author zhoucx 2026/12/05
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * 处理业务异常，直接回传业务自定义的错误码与提示。
     *
     * @param exception 业务异常
     * @return 统一失败响应
     */
    @ExceptionHandler(BusinessException.class)
    public ApiResponse<Void> handleBusinessException(BusinessException exception) {
        logger.warn("业务异常: {}", exception.getMessage());
        return ApiResponse.fail(exception.getCode(), exception.getMessage());
    }

    /**
     * 处理请求体参数校验异常。
     *
     * @param exception 参数校验异常
     * @return 统一失败响应
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ApiResponse<Void> handleMethodArgumentNotValidException(MethodArgumentNotValidException exception) {
        String message = CommonErrorCode.PARAM_ERROR.getMessage();
        if (exception.getBindingResult().getFieldError() != null) {
            message = exception.getBindingResult().getFieldError().getDefaultMessage();
        }
        return ApiResponse.fail(CommonErrorCode.PARAM_ERROR.getCode(), message);
    }

    /**
     * 处理普通参数校验异常。
     *
     * @param exception 参数校验异常
     * @return 统一失败响应
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ApiResponse<Void> handleConstraintViolationException(ConstraintViolationException exception) {
        return ApiResponse.fail(CommonErrorCode.PARAM_ERROR.getCode(), exception.getMessage());
    }

    /**
     * 处理访问不存在接口的异常，避免把 404 误报成 500。
     *
     * @param exception 资源未找到异常
     * @return 统一失败响应
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ApiResponse<Void> handleNoResourceFoundException(NoResourceFoundException exception) {
        return ApiResponse.fail(CommonErrorCode.NOT_FOUND);
    }

    /**
     * 处理未预期的系统异常。
     *
     * @param exception 系统异常
     * @return 统一失败响应
     */
    @ExceptionHandler(Exception.class)
    public ApiResponse<Void> handleException(Exception exception) {
        logger.error("系统异常", exception);
        return ApiResponse.fail(CommonErrorCode.SYSTEM_ERROR);
    }
}
