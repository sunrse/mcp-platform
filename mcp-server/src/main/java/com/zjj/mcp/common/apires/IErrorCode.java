package com.zjj.mcp.common.apires;

/**
 * 统一错误码接口。
 *
 * @author zhoucx 2026/12/05
 */
public interface IErrorCode {

    /**
     * 获取业务状态码。
     *
     * @return 业务状态码
     */
    Integer getCode();

    /**
     * 获取业务提示信息。
     *
     * @return 业务提示信息
     */
    String getMessage();
}
