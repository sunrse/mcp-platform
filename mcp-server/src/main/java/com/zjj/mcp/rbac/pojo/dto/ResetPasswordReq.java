package com.zjj.mcp.rbac.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 重置用户密码请求。
 *
 * @author zhoucx 2026/12/05
 */
@Data
public class ResetPasswordReq {

    @NotBlank(message = "新密码不能为空")
    private String newPassword;
}
