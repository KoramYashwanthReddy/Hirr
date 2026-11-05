package com.hyrrapp.modules.billing.enforcement.security;

import com.hyrrapp.common.communication.InternalServiceAuthenticationToken;
import com.hyrrapp.common.communication.InternalTenantContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Slf4j
@Component
@Order(50)
@RequiredArgsConstructor
public class RecruitmentCrossServiceSecurityFilter extends OncePerRequestFilter {

    private final CrossServiceAuthorizationService crossServiceAuthorizationService;

    public static final String HEADER_INTERNAL_SERVICE = "X-Internal-Service";
    public static final String HEADER_INTERNAL_SECRET = "X-Internal-Secret";

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return !uri.startsWith("/internal/v1/entitlements/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String serviceName = request.getHeader(HEADER_INTERNAL_SERVICE);
        if (!StringUtils.hasText(serviceName)) {
            serviceName = request.getHeader(InternalTenantContext.HEADER_CALLER_SERVICE);
        }

        String secret = request.getHeader(HEADER_INTERNAL_SECRET);
        if (!StringUtils.hasText(secret)) {
            secret = request.getHeader(InternalTenantContext.HEADER_INTERNAL_KEY);
        }

        if (!crossServiceAuthorizationService.isAuthorizedInternalCaller(serviceName, secret)) {
            log.warn("Unauthorized internal entitlement check request to {} from remote: {}",
                    request.getRequestURI(), request.getRemoteAddr());
            response.setStatus(HttpStatus.FORBIDDEN.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write("{\"error\":\"Forbidden\",\"message\":\"Invalid or missing internal service credentials\"}");
            return;
        }

        // Extract tenant ID if present
        String tenantIdHeader = request.getHeader(InternalTenantContext.HEADER_TENANT_ID);
        if (!StringUtils.hasText(tenantIdHeader)) {
            tenantIdHeader = request.getHeader("X-Company-Id");
        }

        if (StringUtils.hasText(tenantIdHeader)) {
            InternalTenantContext.setTenantId(tenantIdHeader.trim());
        }

        InternalServiceAuthenticationToken authToken = new InternalServiceAuthenticationToken(
                serviceName != null ? serviceName.trim() : "internal-service",
                tenantIdHeader,
                null
        );
        SecurityContextHolder.getContext().setAuthentication(authToken);

        try {
            filterChain.doFilter(request, response);
        } finally {
            InternalTenantContext.clear();
        }
    }
}

