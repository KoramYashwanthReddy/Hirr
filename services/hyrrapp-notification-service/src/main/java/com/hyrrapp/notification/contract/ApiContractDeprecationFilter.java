package com.hyrrapp.notification.contract;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Module 41: RFC 8594 & RFC 9110 Compliant API Deprecation Header Filter.
 * Transparently inspects incoming request URIs and attaches standard deprecation headers
 * (Deprecation, Sunset, Link) to responses on legacy unversioned routes.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 50)
public class ApiContractDeprecationFilter extends OncePerRequestFilter {

    public static final String DEPRECATION_HEADER = "Deprecation";
    public static final String SUNSET_HEADER = "Sunset";
    public static final String LINK_HEADER = "Link";

    public static final String DEFAULT_SUNSET_DATE = "Wed, 31 Dec 2026 23:59:59 GMT";

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        String uri = request.getRequestURI();

        // Check if requesting an unversioned legacy notification endpoint
        if (isLegacyUnversionedRoute(uri)) {
            response.setHeader(DEPRECATION_HEADER, "true");
            response.setHeader(SUNSET_HEADER, DEFAULT_SUNSET_DATE);

            String successorPath = resolveSuccessorPath(uri);
            if (successorPath != null) {
                response.setHeader(LINK_HEADER, "<" + successorPath + ">; rel=\"successor-version\"");
            }
        }

        filterChain.doFilter(request, response);
    }

    private boolean isLegacyUnversionedRoute(String uri) {
        if (uri == null) {
            return false;
        }
        // If it starts with /api/v1 or /internal/v1 or /actuator, it is NOT a legacy route
        if (uri.startsWith("/api/v1") || uri.startsWith("/internal/v1") || uri.startsWith("/actuator")) {
            return false;
        }
        // Match unversioned notification and preference paths
        return uri.startsWith("/api/notifications")
                || uri.startsWith("/api/notification-preferences")
                || uri.startsWith("/internal/notifications");
    }

    private String resolveSuccessorPath(String uri) {
        if (uri.startsWith("/api/notifications")) {
            return uri.replaceFirst("^/api/notifications", "/api/v1/notifications");
        }
        if (uri.startsWith("/api/notification-preferences")) {
            return uri.replaceFirst("^/api/notification-preferences", "/api/v1/notification-preferences");
        }
        if (uri.startsWith("/internal/notifications")) {
            return uri.replaceFirst("^/internal/notifications", "/internal/v1/notifications");
        }
        return null;
    }
}

