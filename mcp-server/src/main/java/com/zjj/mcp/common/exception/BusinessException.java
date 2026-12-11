package com.zjj.mcp.common.exception;

import com.zjj.mcp.common.apires.IErrorCode;
import lombok.Getter;

/**
 * 业务异常对象。
 *
 * @author zhoucx 2026/12/05
 */
@Getter
public class BusinessException extends RuntimeException {

    private final Integer code;

    /**
     * 使用业务状态码和提示信息创建异常。
     *
     * @param code    业务状态码
     * @param message 业务提示信息
     */
    public BusinessException(Integer code, String message) {
        super(message);
        this.code = code;
    }

    /**
     * 使用统一错误码创建异常。
     *
     * @param errorCode 统一错误码
     */
    public BusinessException(IErrorCode errorCode) {
        super(errorCode.getMessage());
        this.code = errorCode.getCode();
    }

    /**
     * 抛出业务异常。
     *
     * @param errorCode 统一错误码
     */
    public static void of(IErrorCode errorCode) {
        throw new BusinessException(errorCode);
    }

    /**
     * 抛出带自定义提示的业务异常。
     *
     * @param code    业务状态码
     * @param message 业务提示信息
     */
    public static void of(Integer code, String message) {
        throw new BusinessException(code, message);
    }
}
