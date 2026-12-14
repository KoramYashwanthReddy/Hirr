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

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.security.abuse.BillingRestrictionService restrictionService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.security.abuse.BillingSecurityIncidentService incidentService;

    public void setRestrictionService(com.hyrrapp.modules.billing.security.abuse.BillingRestrictionService restrictionService) {
        this.restrictionService = restrictionService;
    }

    public void setIncidentService(com.hyrrapp.modules.billing.security.abuse.BillingSecurityIncidentService incidentService) {
        this.incidentService = incidentService;
    }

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
                || path.equals("/") || path.contains("dashboard")
                || (path.contains("login") && !path.startsWith("/api/"));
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
        String scope = "ALL_BILLING";
        boolean isBilling = path.contains("/billing") || path.contains("/checkout") || path.contains("/subscription");
        boolean isReferral = path.contains("/referral") || path.contains("/credits") || path.contains("/hirr-credit");

        // Module 91: Request Body Size Exhaustion Protection on Referral Endpoints
        if (isReferral && request.getContentLengthLong() > properties.getReferralMaxRequestBodyBytes()) {
            log.warn("Rejected oversized referral request [size={}] on path {}", request.getContentLengthLong(), path);
            response.setStatus(HttpStatus.PAYLOAD_TOO_LARGE.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            com.hyrrapp.common.api.ErrorResponse errorResponse = com.hyrrapp.common.api.ErrorResponse.of(
                    HttpStatus.PAYLOAD_TOO_LARGE.value(),
                    "Payload Too Large",
                    com.hyrrapp.common.exception.ErrorCode.BAD_REQUEST,
                    "Referral request payload exceeds maximum allowable limit of " + properties.getReferralMaxRequestBodyBytes() + " bytes.",
                    path
            );
            objectMapper.writeValue(response.getWriter(), errorResponse);
            return;
        }

        // Module 19: Request Body Size Exhaustion Protection on Billing Endpoints
        if (isBilling && request.getContentLengthLong() > properties.getBillingMaxRequestBodyBytes()) {
            log.warn("Rejected oversized billing request [size={}] on path {}", request.getContentLengthLong(), path);
            response.setStatus(HttpStatus.PAYLOAD_TOO_LARGE.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            com.hyrrapp.common.api.ErrorResponse errorResponse = com.hyrrapp.common.api.ErrorResponse.of(
                    HttpStatus.PAYLOAD_TOO_LARGE.value(),
                    "Payload Too Large",
                    com.hyrrapp.common.exception.ErrorCode.BAD_REQUEST,
                    "Billing request payload exceeds maximum allowable limit of " + properties.getBillingMaxRequestBodyBytes() + " bytes.",
                    path
            );
            objectMapper.writeValue(response.getWriter(), errorResponse);
            return;
        }

        if ("POST".equalsIgnoreCase(method) && (path.equals("/api/auth/login") || path.equals("/api/auth/register"))) {
            rateType = "auth";
            maxAllowed = properties.getAuthRequestsPerMinute();
        } else if ("PUT".equalsIgnoreCase(method) && path.equals("/api/users/me/password")) {
            rateType = "auth_password_change";
            maxAllowed = properties.getPasswordChangeRequestsPerMinute();
        } else if ("POST".equalsIgnoreCase(method) && (path.equals("/api/auth/send-otp")
                || path.equals("/api/auth/verify-otp"))) {
            rateType = "auth_otp";
            maxAllowed = properties.getAuthOtpRequestsPerMinute();
        } else if ("POST".equalsIgnoreCase(method) && (path.equals("/api/auth/forgot-password")
                || path.equals("/api/auth/reset-password"))) {
            rateType = "auth_recovery";
            maxAllowed = properties.getAuthRecoveryRequestsPerMinute();
        } else if ("POST".equalsIgnoreCase(method) && (path.equals("/api/auth/2fa/verify")
                || path.equals("/api/auth/2fa/resend") || path.equals("/api/auth/2fa/enable")
                || path.equals("/api/auth/2fa/enable/verify") || path.equals("/api/auth/2fa/disable")
                || path.equals("/api/auth/2fa/disable/verify"))) {
            rateType = "auth_two_factor";
            maxAllowed = properties.getAuthTwoFactorRequestsPerMinute();
        } else if (path.equals("/api/v1/customer/checkout/order") || path.startsWith("/api/v1/customer/checkout/order")
                || path.startsWith("/api/v1/billing/checkout")) {
            rateType = "billing_checkout_order";
            scope = "CHECKOUT";
            maxAllowed = properties.getBillingCheckoutInitiationPerMinute();
        } else if (path.equals("/api/v1/billing/payments/verify") || path.equals("/api/v1/customer/checkout/verify")
                || path.contains("/checkout/verify")) {
            rateType = "billing_payment_verify";
            scope = "PAYMENT_VERIFY";
            maxAllowed = properties.getBillingPaymentVerificationPerMinute();
        } else if (path.startsWith("/api/v1/billing/refunds") || path.startsWith("/api/v1/billing/admin/refunds")) {
            rateType = "billing_refund";
            scope = "ALL_BILLING";
            maxAllowed = properties.getBillingRefundInitiationPerMinute();
        } else if (path.contains("/billing/") && (path.contains("/export") || path.endsWith("/csv"))) {
            rateType = "billing_export";
            scope = "EXPORTS";
            maxAllowed = properties.getBillingExportRequestsPerMinute();
        } else if (path.contains("/billing/invoices/") && (path.endsWith("/download") || path.endsWith("/pdf"))) {
            rateType = "billing_invoice_download";
            scope = "ALL_BILLING";
            maxAllowed = properties.getBillingInvoiceDownloadPerMinute();
        } else if (path.startsWith("/api/v1/billing/invoices") || path.startsWith("/api/v1/billing/transactions")
                || path.startsWith("/api/v1/billing/accounts")) {
            rateType = "billing_history";
            scope = "ALL_BILLING";
            maxAllowed = properties.getBillingHistoryPerMinute();
        } else if (path.startsWith("/api/v1/billing/admin") || path.startsWith("/api/super-admin/billing")) {
            rateType = "billing_admin";
            scope = "ADMIN_OPERATIONS";
            maxAllowed = properties.getBillingAdminOperationsPerMinute();
        } else if (path.startsWith("/api/v1/billing/plans") || path.startsWith("/api/v1/billing/catalog")) {
            rateType = "billing_public_catalog";
            scope = "ALL_BILLING";
            maxAllowed = properties.getBillingPublicCatalogPerMinute();
        } else if (path.startsWith("/api/v1/billing/webhooks")) {
            rateType = "billing_webhook";
            scope = "ALL_BILLING";
            maxAllowed = properties.getBillingWebhookIngressPerMinute();
        } else if (path.startsWith("/api/v1/jobs/bulk") || path.startsWith("/api/v1/bulk-jobs") || path.contains("/jobs/bulk")) {
            rateType = "job_bulk";
            maxAllowed = properties.getJobBulkRequestsPerMinute();
        } else if (path.contains("/jobs/search") || path.startsWith("/api/v1/jobs/search") || path.startsWith("/api/jobs/search")) {
            rateType = "job_search";
            maxAllowed = properties.getJobSearchRequestsPerMinute();
        } else if (("POST".equalsIgnoreCase(method) || "PUT".equalsIgnoreCase(method) || "DELETE".equalsIgnoreCase(method) || "PATCH".equalsIgnoreCase(method))
                && (path.startsWith("/api/v1/jobs") || path.startsWith("/api/jobs"))) {
            if (path.contains("/apply")) {
                rateType = "job_apply";
                maxAllowed = properties.getJobApplicationRequestsPerMinute();
            } else {
                rateType = "job_mutation";
                maxAllowed = properties.getJobMutationRequestsPerMinute();
            }
        } else if (path.startsWith("/api/v1/applications") || path.startsWith("/api/applications")) {
            rateType = "job_apply";
            maxAllowed = properties.getJobApplicationRequestsPerMinute();
        } else if ("GET".equalsIgnoreCase(method) && (path.startsWith("/api/v1/jobs") || path.startsWith("/api/jobs"))) {
            rateType = "job_read";
            maxAllowed = properties.getJobReadRequestsPerMinute();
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
        } else if (path.contains("/subscription/operations/reconciliation") || path.contains("/billing/reconciliation")
                || path.contains("/recruiter/consistency") || path.contains("/admin/recruitment/consistency")) {
            rateType = "admin_reconciliation";
            maxAllowed = properties.getAdminReconciliationRequestsPerMinute();
        } else if (path.contains("/subscription/lifecycle") || path.contains("/customer/checkout")) {
            rateType = "subscription_lifecycle";
            maxAllowed = properties.getSubscriptionLifecycleRequestsPerMinute();
        } else if ("POST".equalsIgnoreCase(method) && (path.equals("/api/v1/referrals/velocity/check")
                || path.equals("/api/referrals/velocity/check")
                || path.equals("/api/v1/referrals/anomalies/evaluate")
                || path.equals("/api/referrals/anomalies/evaluate"))) {
            rateType = "referral_evaluation";
            maxAllowed = Math.min(10, properties.getReferralSubmissionRequestsPerMinute());
        } else if (path.startsWith("/api/v1/referrals/candidate-center/links") || path.contains("/referrals/sharing/generate")) {
            rateType = "referral_link_gen";
            maxAllowed = properties.getReferralCandidateLinkGenerationPerMinute();
        } else if (path.contains("/referrals/tokens/resolve") || path.startsWith("/r/")) {
            rateType = "referral_link_resolve";
            maxAllowed = properties.getReferralLinkResolutionRequestsPerMinute();
        } else if (path.equals("/api/v1/referrals/submit") || path.startsWith("/api/v1/referrals/attributions")
                || ("POST".equalsIgnoreCase(method) && (path.equals("/api/v1/referrals") || path.equals("/api/referrals")))) {
            rateType = "referral_submit";
            maxAllowed = properties.getReferralSubmissionRequestsPerMinute();
        } else if (path.contains("/credit-subscription-redemptions") || path.contains("/credit-addon-redemptions")
                || path.contains("/credits/redeem") || path.startsWith("/api/v1/credit-resume-operations")) {
            rateType = "referral_redemption";
            maxAllowed = properties.getReferralRedemptionRequestsPerMinute();
        } else if ((path.contains("/referral") || path.contains("/credit")) && (path.contains("/export") || path.endsWith("/csv") || path.contains("/reports/generate"))) {
            rateType = "referral_export";
            maxAllowed = properties.getReferralExportRequestsPerMinute();
        } else if (path.startsWith("/api/v1/credit-history") || path.contains("/hirr-credit-wallets/me")) {
            rateType = "referral_wallet_history";
            maxAllowed = properties.getReferralWalletHistoryRequestsPerMinute();
        } else {
            rateType = "api";
            maxAllowed = properties.getRequestsPerMinute();
        }

        // Derive rate limit key (prefer authenticated user identity to prevent shared-IP lockout)
        String userIdentifier = extractUserIdentifier(request);
        Long tenantIdLong = com.hyrrapp.common.tenant.TenantContextHolder.getTenantId();
        String tenantId = tenantIdLong != null ? String.valueOf(tenantIdLong) : null;

        // Module 19: Check Active Temporary Abuse Restrictions
        if (isBilling && restrictionService != null) {
            long remainingCooldown = restrictionService.getSecondsRemaining(userIdentifier, clientIp, tenantId, scope);
            if (remainingCooldown > 0) {
                log.warn("Blocked request to [{}] due to active temporary billing restriction: user={}, ip={}, tenant={}, scope={}, remaining={}s",
                        path, userIdentifier, clientIp, tenantId, scope, remainingCooldown);
                response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                response.setHeader("X-Restriction-Active", "true");
                response.setHeader("Retry-After", String.valueOf(remainingCooldown));

                com.hyrrapp.common.api.ErrorResponse errorResponse = com.hyrrapp.common.api.ErrorResponse.of(
                        HttpStatus.TOO_MANY_REQUESTS.value(),
                        "Too Many Requests",
                        com.hyrrapp.common.exception.ErrorCode.RATE_LIMIT_EXCEEDED,
                        "Temporary billing abuse cooling-off restriction is active. Please retry in " + remainingCooldown + " seconds.",
                        path
                );
                objectMapper.writeValue(response.getWriter(), errorResponse);
                return;
            }
        }

        // Derive composite tenant-safe rate limit key
        String rateKey;
        if (tenantId != null && !tenantId.isBlank()) {
            rateKey = "tenant:" + tenantId + ":" + (userIdentifier != null ? "user:" + userIdentifier : clientIp);
        } else if (userIdentifier != null) {
            rateKey = "user:" + userIdentifier;
        } else {
            rateKey = clientIp;
        }

        RateLimitService.RateLimitResult result = rateLimitService.checkLimit(rateType, rateKey, maxAllowed);
        if (result == null) {
            boolean allowed = rateLimitService.tryConsume(rateType, rateKey, maxAllowed);
            result = new RateLimitService.RateLimitResult(allowed, maxAllowed, allowed ? Math.max(0, maxAllowed - 1) : 0, 60);
        }
        response.setHeader("X-RateLimit-Limit", String.valueOf(result.limit()));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(result.remaining()));
        response.setHeader("X-RateLimit-Reset", String.valueOf(result.resetSeconds()));

        if (!result.allowed()) {
            log.warn("Rate limit exceeded for [{}:{}] on path: {}", rateType, rateKey, path);
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setHeader("Retry-After", String.valueOf(result.resetSeconds()));

            if (isBilling && incidentService != null && (rateType.startsWith("billing_checkout") || rateType.startsWith("billing_payment") || rateType.startsWith("billing_refund") || rateType.startsWith("billing_export"))) {
                try {
                    incidentService.recordIncident(com.hyrrapp.modules.billing.security.abuse.dto.BillingAbuseDtos.BillingSecurityIncidentDto.builder()
                            .incidentType(com.hyrrapp.modules.billing.security.abuse.dto.BillingAbuseDtos.BillingIncidentType.PAYMENT_VERIFICATION_ABUSE.name())
                            .severity(com.hyrrapp.modules.billing.security.abuse.dto.BillingAbuseDtos.BillingIncidentSeverity.MEDIUM.name())
                            .actorId(userIdentifier)
                            .tenantId(tenantId)
                            .clientIp(clientIp)
                            .endpoint(path)
                            .summary("Rate limit exceeded on sensitive billing endpoint: " + rateType)
                            .detailsJson(String.format("{\"rateType\":\"%s\",\"limit\":%d}", rateType, result.limit()))
                            .build());
                } catch (Exception ignored) {}
            }

            com.hyrrapp.common.api.ErrorResponse errorResponse = com.hyrrapp.common.api.ErrorResponse.of(
                    HttpStatus.TOO_MANY_REQUESTS.value(),
                    "Too Many Requests",
                    com.hyrrapp.common.exception.ErrorCode.RATE_LIMIT_EXCEEDED,
                    "Rate limit exceeded for " + rateType + ". Please retry in " + result.resetSeconds() + " seconds.",
                    path
            );

            objectMapper.writeValue(response.getWriter(), errorResponse);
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
        String remoteAddr = normalizeIpLiteral(request.getRemoteAddr());
        if (remoteAddr == null) return "UNKNOWN";
        if (!properties.isTrustForwardedHeaders() || !isProxyTrusted(remoteAddr)) return remoteAddr;

        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor == null || forwardedFor.isBlank()) return remoteAddr;

        String[] forwardedHops = forwardedFor.split(",");
        String currentHop = remoteAddr;
        for (int index = forwardedHops.length - 1; index >= 0; index--) {
            if (!isProxyTrusted(currentHop)) return currentHop;
            String nextHop = normalizeIpLiteral(forwardedHops[index]);
            if (nextHop == null) return remoteAddr;
            currentHop = nextHop;
        }
        return currentHop;
    }

    private boolean isProxyTrusted(String remoteAddr) {
        if (properties.getTrustedProxies() != null) {
            for (String trustedProxy : properties.getTrustedProxies()) {
                if (remoteAddr.equals(normalizeIpLiteral(trustedProxy))) return true;
            }
        }
        return "127.0.0.1".equals(remoteAddr) || "0:0:0:0:0:0:0:1".equals(remoteAddr) || "::1".equals(remoteAddr);
    }

    private String normalizeIpLiteral(String value) {
        if (value == null || value.isBlank()) return null;
        String candidate = value.trim();
        if (IP_V4_PATTERN.matcher(candidate).matches()) return candidate;
        if (!candidate.contains(":") || !candidate.matches("[0-9a-fA-F:.]+")) return null;
        try {
            java.net.InetAddress address = java.net.InetAddress.getByName(candidate);
            return address instanceof java.net.Inet6Address ? address.getHostAddress() : null;
        } catch (java.net.UnknownHostException invalidAddress) {
            return null;
        }
    }
}
