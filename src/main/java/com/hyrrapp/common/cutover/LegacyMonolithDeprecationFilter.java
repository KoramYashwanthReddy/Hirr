package com.hyrrapp.common.cutover;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * RFC 8594-compliant HTTP header filter signalling deprecation, sunset date,
 * and canonical target microservices for legacy monolith endpoints.
 */
@Component
public class LegacyMonolithDeprecationFilter extends OncePerRequestFilter {

    public static final String HEADER_DEPRECATION = "Deprecation";
    public static final String HEADER_SUNSET = "Sunset";
    public static final String HEADER_LINK = "Link";
    public static final String HEADER_ARCH_STATUS = "X-Architecture-Status";
    public static final String HEADER_CANONICAL_TARGET = "X-Canonical-Target";

    private static final String DEFAULT_SUNSET_DATE = "Wed, 31 Dec 2026 23:59:59 GMT";
    private static final String DEFAULT_LINK = "<https://api.hyrrapp.com/docs/migration>; rel=\"successor-version\"";

    @Override
    public void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String uri = request.getRequestURI();
        if (uri != null && (uri.startsWith("/api") || uri.startsWith("/internal"))) {
            response.setHeader(HEADER_DEPRECATION, "true");
            response.setHeader(HEADER_SUNSET, DEFAULT_SUNSET_DATE);
            response.setHeader(HEADER_LINK, DEFAULT_LINK);
            response.setHeader(HEADER_ARCH_STATUS, "DEPRECATED_LEGACY_MONOLITH");
            response.setHeader(HEADER_CANONICAL_TARGET, "services/*");
        }
        filterChain.doFilter(request, response);
    }
}
