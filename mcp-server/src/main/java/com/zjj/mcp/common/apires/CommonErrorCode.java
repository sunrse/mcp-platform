package com.zjj.mcp.common.apires;

/**
 * 通用错误码枚举。
 *
 * @author zhoucx 2026/12/05
 */
public enum CommonErrorCode implements IErrorCode {

    SUCCESS(200, "success"),
    PARAM_ERROR(400, "请求参数错误"),
    UNAUTHORIZED(401, "登录已过期，请重新登录"),
    FORBIDDEN(403, "没有操作权限"),
    NOT_FOUND(404, "请求的资源不存在"),
    SYSTEM_ERROR(500, "系统异常，请联系管理员并提供 traceId");

    private final Integer code;
    private final String message;

    CommonErrorCode(Integer code, String message) {
        this.code = code;
        this.message = message;
    }

    /**
     * 获取业务状态码。
     *
     * @return 业务状态码
     */
    @Override
    public Integer getCode() {
        return code;
    }

    /**
     * 获取业务提示信息。
     *
     * @return 业务提示信息
     */
    @Override
    public String getMessage() {
        return message;
    }
}
