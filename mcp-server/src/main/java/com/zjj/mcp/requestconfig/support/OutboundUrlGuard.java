package com.zjj.mcp.requestconfig.support;

import com.zjj.mcp.common.apires.CommonErrorCode;
import com.zjj.mcp.common.exception.BusinessException;

import java.net.InetAddress;
import java.net.URI;

/**
 * 出站 HTTP 请求地址校验，防止 SSRF（服务端被诱导访问内网）。
 *
 * <p>只允许 http/https，并拒绝回环、内网、链路本地与组播地址。DNS 解析到多个地址时任一被禁即拒绝。</p>
 *
 * <p>shortcut: 只在发起前校验一次，无法防住解析后立刻改变指向的 DNS rebinding；需要更强保证时改为自定义 DNS 解析器。</p>
 *
 * @author zhoucx 2026/12/05
 */
public final class OutboundUrlGuard {

    /**
     * 校验请求地址是否可安全出站。
     *
     * @param url 原始请求地址
     * @throws BusinessException 地址非法、协议不支持或指向内网/本机时抛出
     */
    public static void check(String url) {
        // 1、必须能解析成带协议的 URI，且协议只允许 http/https。
        URI uri;
        try {
            uri = new URI(url);
        } catch (Exception exception) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "请求地址不合法：" + url);
        }
        String scheme = uri.getScheme();
        if (scheme == null || !("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "只允许 http/https 请求：" + url);
        }
        String host = uri.getHost();
        if (host == null || host.trim().isEmpty()) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "请求地址缺少主机名：" + url);
        }

        // 2、解析主机名，任一解析结果指向内网/本机都拒绝。
        InetAddress[] addresses;
        try {
            addresses = InetAddress.getAllByName(host);
        } catch (Exception exception) {
            throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "请求地址无法解析：" + host);
        }
        for (InetAddress address : addresses) {
            if (isBlocked(address)) {
                throw new BusinessException(CommonErrorCode.PARAM_ERROR.getCode(), "禁止访问内网或本机地址：" + host);
            }
        }
    }

    /**
     * 判断地址是否属于禁止访问的范围。
     *
     * @param address 解析后的 IP 地址
     * @return true 表示禁止
     */
    private static boolean isBlocked(InetAddress address) {
        return address.isAnyLocalAddress()      // 0.0.0.0 等
                || address.isLoopbackAddress()  // 127.0.0.0/8、::1
                || address.isLinkLocalAddress() // 169.254.0.0/16（含云元数据 169.254.169.254）、fe80::/10
                || address.isSiteLocalAddress() // 10/8、172.16/12、192.168/16
                || address.isMulticastAddress();
    }

    private OutboundUrlGuard() {
    }
}
