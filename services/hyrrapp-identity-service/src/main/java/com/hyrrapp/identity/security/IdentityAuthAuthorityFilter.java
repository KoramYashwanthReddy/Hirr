package com.hyrrapp.identity.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/** Blocks identity-service auth writes until the single-writer cutover is explicitly authorized. */
@Component
public class IdentityAuthAuthorityFilter extends OncePerRequestFilter {

    @Value("${hyrrapp.identity.authoritative-write-enabled:false}")
    private boolean authoritativeWriteEnabled;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (authoritativeWriteEnabled) return true;
        String path = request.getServletPath();
        if (!StringUtils.hasText(path)) path = request.getRequestURI();
        return !(path.startsWith("/api/auth/") || path.startsWith("/api/v1/identity/"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setHeader("Cache-Control", "no-store");
        response.getWriter().write("{\"success\":false,\"message\":\"Identity authentication is not the authoritative writer\",\"code\":\"IDENTITY_WRITER_DISABLED\"}");
    }
}
