package com.zjj.mcp.common.apires;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 统一接口响应对象。
 *
 * @author zhoucx 2026/12/05
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ApiResponse<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer code;
    private String message;
    private T data;

    /**
     * 构建带数据的成功响应。
     *
     * @param data 响应数据
     * @param <T>  响应数据类型
     * @return 成功响应对象
     */
    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<T>(CommonErrorCode.SUCCESS.getCode(), CommonErrorCode.SUCCESS.getMessage(), data);
    }

    /**
     * 构建不带数据的成功响应。
     *
     * @param <T> 响应数据类型
     * @return 成功响应对象
     */
    public static <T> ApiResponse<T> success() {
        return new ApiResponse<T>(CommonErrorCode.SUCCESS.getCode(), CommonErrorCode.SUCCESS.getMessage(), null);
    }

    /**
     * 构建失败响应。
     *
     * @param errorCode 错误码对象
     * @param <T>       响应数据类型
     * @return 失败响应对象
     */
    public static <T> ApiResponse<T> fail(IErrorCode errorCode) {
        return new ApiResponse<T>(errorCode.getCode(), errorCode.getMessage(), null);
    }

    /**
     * 使用指定状态码和提示信息构建失败响应。
     *
     * @param code    业务状态码
     * @param message 业务提示信息
     * @param <T>     响应数据类型
     * @return 失败响应对象
     */
    public static <T> ApiResponse<T> fail(Integer code, String message) {
        return new ApiResponse<T>(code, message, null);
    }
}
