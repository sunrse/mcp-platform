package com.zjj.mcp.requestconfig.support;

import com.zjj.mcp.common.exception.BusinessException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * {@link OutboundUrlGuard} 出站地址校验单元测试。
 *
 * <p>SSRF 底线：只允许 http/https，且禁止任何指向内网/本机的地址。</p>
 *
 * @author zhoucx 2026/12/05
 */
class OutboundUrlGuardTest {

    /**
     * 回环与内网地址必须被拒。
     */
    @Test
    void rejectInternalAddress() {
        assertThrows(BusinessException.class, () -> OutboundUrlGuard.check("http://127.0.0.1:8080/x"));
        assertThrows(BusinessException.class, () -> OutboundUrlGuard.check("http://localhost/x"));
        assertThrows(BusinessException.class, () -> OutboundUrlGuard.check("http://0.0.0.0/x"));
        assertThrows(BusinessException.class, () -> OutboundUrlGuard.check("http://192.168.1.1/x"));
        assertThrows(BusinessException.class, () -> OutboundUrlGuard.check("http://169.254.169.254/latest/meta-data"));
    }

    /**
     * 非 http/https 协议必须被拒。
     */
    @Test
    void rejectNonHttpScheme() {
        assertThrows(BusinessException.class, () -> OutboundUrlGuard.check("file:///etc/passwd"));
        assertThrows(BusinessException.class, () -> OutboundUrlGuard.check("ftp://example.com/x"));
    }

    /**
     * 非法地址必须被拒，而不是抛未受控异常。
     */
    @Test
    void rejectMalformedUrl() {
        assertThrows(BusinessException.class, () -> OutboundUrlGuard.check("not a url"));
        assertThrows(BusinessException.class, () -> OutboundUrlGuard.check("http://"));
    }

    /**
     * 公网地址必须放行（用 IP 字面量，避免测试依赖 DNS）。
     */
    @Test
    void acceptPublicAddress() {
        assertDoesNotThrow(() -> OutboundUrlGuard.check("http://8.8.8.8/path"));
    }
}
