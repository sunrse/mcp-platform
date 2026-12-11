package com.zjj.mcp.common.trace;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * traceId 过滤器：给每个请求分配一个可追踪的编号。
 *
 * <p>作用：日志和审计记录里都带上同一个 traceId，出问题时报一个编号就能查到整条链路。</p>
 *
 * @author zhoucx 2026/12/05
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@Component
public class TraceIdFilter extends OncePerRequestFilter {

    /** 上游传入或返回给调用方的 traceId 请求头名称 */
    public static final String TRACE_ID_HEADER = "X-Trace-Id";

    /** 日志 MDC 中的 key，logback 用 %X{traceId} 取用 */
    public static final String TRACE_ID_MDC_KEY = "traceId";

    /**
     * 为当前请求准备 traceId，并在请求结束后清理。
     *
     * @param request     当前请求
     * @param response    当前响应
     * @param filterChain 后续过滤器链
     * @throws ServletException Servlet 处理异常
     * @throws IOException      IO 异常
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        // 1、优先复用上游传来的 traceId（网关/客户端已生成时保持一致），没有则新生成一个
        String traceId = request.getHeader(TRACE_ID_HEADER);
        if (StrUtil.isBlank(traceId)) {
            traceId = IdUtil.fastSimpleUUID();
        }

        // 2、写入 MDC，供日志和审计使用；3、同时回传给调用方，便于按编号排查
        MDC.put(TRACE_ID_MDC_KEY, traceId);
        response.setHeader(TRACE_ID_HEADER, traceId);
        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove(TRACE_ID_MDC_KEY);
        }
    }

    /**
     * 获取当前请求的 traceId。
     *
     * @return 当前 traceId，不在请求线程中时返回空字符串
     */
    public static String currentTraceId() {
        String traceId = MDC.get(TRACE_ID_MDC_KEY);
        return traceId == null ? "" : traceId;
    }
}
