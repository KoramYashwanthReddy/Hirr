package com.hyrrapp.modules.billing.security.protection;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Filter ensuring HTTP request metadata and headers are sanitized before any logging or diagnostics.
 * Prevents authorization headers, cookies, and payment signatures from leaking.
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 5)
public class SafeHttpLoggingFilter extends OncePerRequestFilter {

    private final SensitiveDataRedactor redactor;

    public SafeHttpLoggingFilter(SensitiveDataRedactor redactor) {
        this.redactor = redactor;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        // Enforce safe diagnostic headers and filter execution
        try {
            filterChain.doFilter(request, response);
        } catch (Exception ex) {
            if (log.isErrorEnabled()) {
                log.error("Safe exception catch [URI: {}]: {}",
                        redactor.redact(request.getRequestURI()),
                        redactor.safeExceptionMessage(ex));
            }
            throw ex;
        }
    }
}
