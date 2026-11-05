package com.hyrrapp.modules.search.abuse.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ErrorResponse;
import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.config.RateLimitService.RateLimitResult;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.search.abuse.service.SearchAbuseProtectionService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Intelligent Query Abuse Protection and Rate Limiting Filter for HUSP Module 84.
 * Intercepts search requests across candidate discovery, suggestions, exports, and query builders.
 */
@Slf4j
@Component
@Order(-10)
public class SearchAbuseProtectionFilter extends OncePerRequestFilter {

    private final SearchAbuseProtectionService abuseService;
    private final ObjectMapper objectMapper;
    private final ObjectProvider<JwtTokenProvider> tokenProviderSupplier;

    @Autowired
    public SearchAbuseProtectionFilter(SearchAbuseProtectionService abuseService,
                                       ObjectMapper objectMapper,
                                       ObjectProvider<JwtTokenProvider> tokenProviderSupplier) {
        this.abuseService = abuseService;
        this.objectMapper = objectMapper;
        this.tokenProviderSupplier = tokenProviderSupplier;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        // Only inspect search APIs
        return !(path.startsWith("/api/v1/search") || path.startsWith("/api/search"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String path = request.getRequestURI();
        String clientIp = getClientIp(request);
        String actorId = extractActorId(request);
        Long tenantId = TenantContextHolder.getTenantId();

        // Categorize endpoint
        String endpointType = "GENERAL";
        if (path.contains("/search/people") || path.contains("/search/candidates")) {
            endpointType = "CANDIDATE";
        } else if (path.contains("/search/suggestions")) {
            endpointType = "SUGGESTION";
        } else if (path.contains("/search/exports") || path.contains("/search/reports")) {
            endpointType = "EXPORT";
        }

        // 1. Check if actor or IP is under active administrative restriction
        if (abuseService.isRestricted(actorId, clientIp, endpointType)) {
            log.warn("Blocked search request from restricted client [actor={}, ip={}] on path: {}", actorId, clientIp, path);
            response.setStatus(HttpStatus.FORBIDDEN.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setHeader("X-Search-Protection", "HUSP-Module-84-Restricted");

            ErrorResponse err = ErrorResponse.of(
                    HttpStatus.FORBIDDEN.value(),
                    "Access Restricted",
                    ErrorCode.FORBIDDEN,
                    "Search operations temporarily restricted due to suspicious activity. Contact administration.",
                    path
            );
            objectMapper.writeValue(response.getWriter(), err);
            return;
        }

        // 2. Evaluate rate limit
        RateLimitResult rateResult = abuseService.checkSearchRateLimit(endpointType, actorId, clientIp, tenantId);
        response.setHeader("X-RateLimit-Limit", String.valueOf(rateResult.limit()));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(rateResult.remaining()));
        response.setHeader("X-RateLimit-Reset", String.valueOf(rateResult.resetSeconds()));
        response.setHeader("X-Search-Protection", "HUSP-Module-84-Active");

        if (!rateResult.allowed()) {
            log.warn("Search rate limit exceeded for [type={}, actor={}, ip={}] on path: {}", endpointType, actorId, clientIp, path);
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setHeader("Retry-After", String.valueOf(rateResult.resetSeconds()));

            ErrorResponse err = ErrorResponse.of(
                    HttpStatus.TOO_MANY_REQUESTS.value(),
                    "Too Many Requests",
                    ErrorCode.RATE_LIMIT_EXCEEDED,
                    String.format("Search rate limit exceeded for category [%s]. Retry after %d seconds.", endpointType, rateResult.resetSeconds()),
                    path
            );
            objectMapper.writeValue(response.getWriter(), err);
            return;
        }

        filterChain.doFilter(request, response);
    }

    private String extractActorId(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7).trim();
            JwtTokenProvider provider = tokenProviderSupplier.getIfAvailable();
            if (provider != null && !token.isBlank()) {
                try {
                    return provider.getUsernameFromToken(token);
                } catch (Exception ignored) {
                    // fall back
                }
            }
        }
        return null;
    }

    private String getClientIp(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isBlank()) {
            return xForwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "127.0.0.1";
    }
}

