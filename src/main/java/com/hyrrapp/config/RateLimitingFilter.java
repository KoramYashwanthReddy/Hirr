package com.hyrrapp.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;

/**
 * Enterprise tiered API Rate Limiting Filter (Module 28).
 * Enforces risk-based request limits across Company Verification workflows, exports,
 * file uploads, bulk actions, and administrative recovery.
 */
@Component
@Slf4j
public class RateLimitingFilter extends OncePerRequestFilter {

    private final RateLimiterProperties properties;
    private final ObjectMapper objectMapper;
    private final RateLimitService rateLimitService;
    private final ObjectProvider<JwtTokenProvider> tokenProviderSupplier;

    public RateLimitingFilter(RateLimiterProperties properties, ObjectMapper objectMapper, RateLimitService rateLimitService) {
        this(properties, objectMapper, rateLimitService, new ObjectProvider<>() {
            @Override
            public JwtTokenProvider getObject(Object... args) { return null; }
            @Override
            public JwtTokenProvider getIfAvailable() { return null; }
            @Override
            public JwtTokenProvider getIfUnique() { return null; }
            @Override
            public JwtTokenProvider getObject() { return null; }
        });
    }

    @Autowired
    public RateLimitingFilter(RateLimiterProperties properties, ObjectMapper objectMapper,
                              RateLimitService rateLimitService, ObjectProvider<JwtTokenProvider> tokenProviderSupplier) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.rateLimitService = rateLimitService;
        this.tokenProviderSupplier = tokenProviderSupplier;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) throws ServletException {
        String path = request.getRequestURI();
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        return path.endsWith(".html") || path.endsWith(".css") || path.endsWith(".js")
                || path.endsWith(".png") || path.endsWith(".jpg") || path.endsWith(".svg")
                || path.endsWith(".ico") || path.endsWith(".woff") || path.endsWith(".woff2")
                || path.startsWith("/assets/") || path.startsWith("/css/") || path.startsWith("/js/")
                || path.equals("/") || path.contains("dashboard") || path.contains("login");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        if (!properties.isEnabled()) {
            filterChain.doFilter(request, response);
            return;
        }

        String path = request.getRequestURI();
        String method = request.getMethod();
        String clientIp = getClientIp(request);

        // Determine tiered rate limit policy based on endpoint sensitivity
        String rateType;
        int maxAllowed;

        if (path.startsWith("/api/auth/login") || path.startsWith("/api/auth/register")) {
            rateType = "auth";
            maxAllowed = properties.getAuthRequestsPerMinute();
        } else if (path.contains("/verification/reports/export") || path.contains("/verification/reports/exports")) {
            rateType = "verif_export";
            maxAllowed = properties.getVerificationExportRequestsPerMinute();
        } else if ("POST".equalsIgnoreCase(method) && (path.contains("/company-verification/documents") || path.endsWith("/replace"))) {
            rateType = "verif_upload";
            maxAllowed = properties.getVerificationUploadRequestsPerMinute();
        } else if (path.contains("/company-verification/documents/") && (path.endsWith("/download") || path.endsWith("/preview"))) {
            rateType = "verif_download";
            maxAllowed = properties.getVerificationDownloadRequestsPerMinute();
        } else if ("POST".equalsIgnoreCase(method) && (path.equals("/api/company-verification/submit") || path.equals("/api/company-verification/cases"))) {
            rateType = "verif_submit";
            maxAllowed = properties.getVerificationSubmitRequestsPerMinute();
        } else if (path.startsWith("/api/v1/verification/bulk")) {
            rateType = "verif_bulk";
            maxAllowed = properties.getVerificationBulkRequestsPerMinute();
        } else if ((path.startsWith("/api/v1/verification/jobs/") && (path.endsWith("/retry") || path.endsWith("/cancel")))
                || path.equals("/api/v1/verification/sync/reconcile")) {
            rateType = "verif_recovery";
            maxAllowed = properties.getVerificationRecoveryRequestsPerMinute();
        } else if (path.startsWith("/api/v1/verification/reports")) {
            rateType = "verif_report";
            maxAllowed = properties.getVerificationReportRequestsPerMinute();
        } else if (path.contains("/profile/analytics/") || path.contains("/profiles/insights") || path.contains("/profiles/recommendations")) {
            rateType = "premium_insights";
            maxAllowed = properties.getPremiumInsightsRequestsPerMinute();
        } else if (path.contains("/workspace/usage/") && path.endsWith("/consume")) {
            rateType = "quota_consume";
            maxAllowed = properties.getWorkspaceQuotaConsumeRequestsPerMinute();
        } else if (path.contains("/subscription/operations/reconciliation") || path.contains("/billing/reconciliation")) {
            rateType = "admin_reconciliation";
            maxAllowed = properties.getAdminReconciliationRequestsPerMinute();
        } else if (path.contains("/subscription/lifecycle") || path.contains("/customer/checkout")) {
            rateType = "subscription_lifecycle";
            maxAllowed = properties.getSubscriptionLifecycleRequestsPerMinute();
        } else {
            rateType = "api";
            maxAllowed = properties.getRequestsPerMinute();
        }

        // Derive rate limit key (prefer authenticated user identity to prevent shared-IP lockout)
        String userIdentifier = extractUserIdentifier(request);
        String rateKey = (userIdentifier != null) ? "user:" + userIdentifier : clientIp;

        boolean allowed = rateLimitService.tryConsume(rateType, rateKey, maxAllowed);

        if (!allowed) {
            log.warn("Rate limit exceeded for [{}:{}] on path: {}", rateType, rateKey, path);
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setHeader("Retry-After", "60");

            Map<String, Object> errorBody = Map.of(
                    "success", false,
                    "message", "Rate limit exceeded. Please try again in 60 seconds.",
                    "status", 429,
                    "rateType", rateType,
                    "timestamp", Instant.now().toString()
            );

            objectMapper.writeValue(response.getWriter(), errorBody);
            return;
        }

        filterChain.doFilter(request, response);
    }

    private String extractUserIdentifier(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7).trim();
            JwtTokenProvider provider = tokenProviderSupplier.getIfAvailable();
            if (provider != null && !token.isBlank()) {
                try {
                    return provider.getUsernameFromToken(token);
                } catch (Exception ignored) {
                    // Invalid/expired token -> fall back to client IP
                }
            }
        }
        return null;
    }

    private static final java.util.regex.Pattern IP_V4_PATTERN = java.util.regex.Pattern.compile(
            "^((25[0-5]|(2[0-4]|1\\d|[1-9]|)\\d)\\.){3}(25[0-5]|(2[0-4]|1\\d|[1-9]|)\\d)$"
    );

    private String getClientIp(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isBlank()) {
            String candidate = xForwardedFor.split(",")[0].trim();
            // Reject any candidate containing control characters or whitespace
            if (!candidate.contains(" ") && !candidate.contains("\r") && !candidate.contains("\n")) {
                if (IP_V4_PATTERN.matcher(candidate).matches() || candidate.contains(":")) {
                    return candidate;
                }
            }
        }
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "127.0.0.1";
    }
}
