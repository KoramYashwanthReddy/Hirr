package com.hyrrapp.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@Slf4j
public class CorrelationFilter extends OncePerRequestFilter {

    public static final String CORRELATION_HEADER = CorrelationContext.HEADER_REQUEST_ID;
    public static final String ALT_CORRELATION_HEADER = CorrelationContext.HEADER_CORRELATION_ID;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String incomingId = request.getHeader(CORRELATION_HEADER);
        if (incomingId == null || incomingId.isBlank()) {
            incomingId = request.getHeader(ALT_CORRELATION_HEADER);
        }

        String safeId = CorrelationContext.sanitizeOrGenerate(incomingId);

        MDC.put(CorrelationContext.MDC_KEY_REQUEST_ID, safeId);
        MDC.put(CorrelationContext.MDC_KEY_CORRELATION_ID, safeId);
        MDC.put("clientIp", getClientIp(request));

        response.setHeader(CORRELATION_HEADER, safeId);
        response.setHeader(ALT_CORRELATION_HEADER, safeId);

        try {
            filterChain.doFilter(request, response);
        } finally {
            CorrelationContext.clear();
            MDC.remove("clientIp");
            MDC.clear();
        }
    }

    private String getClientIp(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isBlank()) {
            return xForwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}

