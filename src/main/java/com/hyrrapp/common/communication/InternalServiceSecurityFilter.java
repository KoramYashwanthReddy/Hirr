package com.hyrrapp.common.communication;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Security filter that protects internal service endpoints (/internal/**)
 * by verifying time-bound cryptographic HMAC signatures, service JWT tokens, or authenticated pre-shared keys,
 * enforcing replay protection via ReplayNonceGuard, caller allowlist validation,
 * fine-grained service-to-service authorization matrix evaluation, and delegated user context extraction.
 */
@Slf4j
@Component
public class InternalServiceSecurityFilter extends OncePerRequestFilter {

    private final InternalServiceProperties properties;
    private final ReplayNonceGuard replayNonceGuard;
    private final InternalServiceAuthorizer authorizer;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.auth.security.JwtTokenProvider> tokenProviderSupplier;

    public InternalServiceSecurityFilter(InternalServiceProperties properties) {
        this(properties, new ReplayNonceGuard(), null, null);
    }

    public InternalServiceSecurityFilter(InternalServiceProperties properties, ReplayNonceGuard replayNonceGuard) {
        this(properties, replayNonceGuard, null, null);
    }

    public InternalServiceSecurityFilter(InternalServiceProperties properties, ReplayNonceGuard replayNonceGuard, InternalServiceAuthorizer authorizer) {
        this(properties, replayNonceGuard, authorizer, null);
    }

    @Autowired
    public InternalServiceSecurityFilter(
            InternalServiceProperties properties,
            @Autowired(required = false) ReplayNonceGuard replayNonceGuard,
            @Autowired(required = false) InternalServiceAuthorizer authorizer,
            @Autowired(required = false) org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.auth.security.JwtTokenProvider> tokenProviderSupplier) {
        this.properties = properties;
        this.replayNonceGuard = replayNonceGuard != null ? replayNonceGuard : new ReplayNonceGuard();
        this.authorizer = authorizer != null ? authorizer : new InternalServiceAuthorizer();
        this.tokenProviderSupplier = tokenProviderSupplier;
    }

    public ReplayNonceGuard getReplayNonceGuard() {
        return this.replayNonceGuard;
    }

    public InternalServiceAuthorizer getAuthorizer() {
        return this.authorizer;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return !uri.startsWith("/internal/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String expectedKey = properties.getInternalServiceKey();
        if (!StringUtils.hasText(expectedKey)) {
            log.error("Internal service security key is not configured; denying access to {}", request.getRequestURI());
            sendForbiddenResponse(response, "Internal service authentication is unconfigured");
            return;
        }

        String callerServiceHeader = request.getHeader(InternalTenantContext.HEADER_CALLER_SERVICE);
        String callerService = StringUtils.hasText(callerServiceHeader) ? callerServiceHeader.trim() : "unknown-service";

        String signatureHeader = request.getHeader(InternalHmacSigner.HEADER_SIGNATURE);
        String timestampHeader = request.getHeader(InternalHmacSigner.HEADER_TIMESTAMP);
        String nonceHeader = request.getHeader(InternalHmacSigner.HEADER_NONCE);
        if (!StringUtils.hasText(nonceHeader)) {
            nonceHeader = request.getHeader("X-Request-ID");
        }
        String internalKeyHeader = request.getHeader(InternalTenantContext.HEADER_INTERNAL_KEY);

        boolean authenticated = false;

        // 1. Primary Authentication: Signed Service JWT Token (OAuth 2.0)
        String authHeader = request.getHeader("Authorization");
        if (StringUtils.hasText(authHeader) && authHeader.regionMatches(true, 0, "Bearer ", 0, 7)) {
            String token = authHeader.substring(7).trim();
            com.hyrrapp.modules.auth.security.JwtTokenProvider provider = tokenProviderSupplier != null ? tokenProviderSupplier.getIfAvailable() : null;
            if (provider != null) {
                if (provider.isServiceToken(token)) {
                    if (provider.validateServiceToken(token, properties.getLocalServiceName())) {
                        callerService = provider.getUsernameFromToken(token);
                        authenticated = true;
                    } else {
                        log.warn("Invalid or audience-mismatched service token on URI: {}", request.getRequestURI());
                        sendForbiddenResponse(response, "Invalid or expired service token");
                        return;
                    }
                } else if (provider.validateToken(token)) {
                    log.warn("User token rejected on internal endpoint: {} from remote: {}", request.getRequestURI(), request.getRemoteAddr());
                    sendForbiddenResponse(response, "User tokens cannot be used as internal service credentials");
                    return;
                }
            }
        }

        // 2. Cryptographic HMAC Request Signature
        if (!authenticated && StringUtils.hasText(signatureHeader) && StringUtils.hasText(timestampHeader)) {
            String fullPath = request.getRequestURI();
            if (StringUtils.hasText(request.getQueryString())) {
                fullPath = fullPath + "?" + request.getQueryString();
            }

            boolean signatureValid = InternalHmacSigner.verify(
                    signatureHeader,
                    timestampHeader,
                    callerService,
                    request.getMethod(),
                    fullPath,
                    nonceHeader,
                    expectedKey
            );

            if (signatureValid) {
                // Enforce bounded replay protection if nonce is provided
                if (StringUtils.hasText(nonceHeader)) {
                    long timestampMs;
                    try {
                        timestampMs = Long.parseLong(timestampHeader.trim());
                    } catch (NumberFormatException e) {
                        sendForbiddenResponse(response, "Invalid timestamp format in request header");
                        return;
                    }
                    if (!replayNonceGuard.recordAndValidate(callerService, nonceHeader, timestampMs)) {
                        log.warn("Replay attack detected or duplicate nonce '{}' from caller: {}", nonceHeader, callerService);
                        sendForbiddenResponse(response, "Replay attack detected: duplicate or expired request nonce");
                        return;
                    }
                }
                authenticated = true;
            } else {
                log.warn("Invalid or expired internal HMAC signature on URI: {} from caller: {}",
                        request.getRequestURI(), callerService);
                sendForbiddenResponse(response, "Invalid or expired internal HMAC signature");
                return;
            }
        }

        // 3. Fallback Authentication: Constant-time pre-shared key verification
        if (!authenticated && StringUtils.hasText(internalKeyHeader)) {
            byte[] expectedBytes = expectedKey.getBytes(StandardCharsets.UTF_8);
            byte[] actualBytes = internalKeyHeader.trim().getBytes(StandardCharsets.UTF_8);
            if (MessageDigest.isEqual(expectedBytes, actualBytes)) {
                authenticated = true;
            }
        }

        if (!authenticated) {
            log.warn("Unauthorized internal service access attempt on URI: {} from remote: {}",
                    request.getRequestURI(), request.getRemoteAddr());
            sendForbiddenResponse(response, "Missing or invalid internal service credentials");
            return;
        }

        // 4. Caller Identity Allowlist Enforcement
        if (!properties.isCallerAllowed(callerService)) {
            log.warn("Unauthorized or unrecognized internal service caller identity '{}' on URI: {}",
                    callerService, request.getRequestURI());
            sendForbiddenResponse(response, "Unauthorized or unrecognized internal service caller: " + callerService);
            return;
        }

        // 5. Fine-Grained Authorization Matrix Evaluation
        if (authorizer != null && !authorizer.isAuthorized(callerService, properties.getLocalServiceName(), request.getMethod(), request.getRequestURI())) {
            log.warn("Caller service '{}' is not authorized for {} on URI: {}",
                    callerService, request.getMethod(), request.getRequestURI());
            sendForbiddenResponse(response, "Caller service '" + callerService + "' is not authorized for " + request.getMethod() + " " + request.getRequestURI());
            return;
        }

        // 6. Establish Correlation, Distributed Tracing & Authenticated Security Context
        String incomingRequestId = request.getHeader(com.hyrrapp.config.CorrelationContext.HEADER_REQUEST_ID);
        String safeRequestId = com.hyrrapp.config.CorrelationContext.sanitizeOrGenerate(incomingRequestId);
        String incomingCorrelationId = request.getHeader(com.hyrrapp.config.CorrelationContext.HEADER_CORRELATION_ID);
        String safeCorrelationId = (incomingCorrelationId != null && !incomingCorrelationId.isBlank())
                ? com.hyrrapp.config.CorrelationContext.sanitizeOrGenerate(incomingCorrelationId)
                : safeRequestId;
        String incomingTraceparent = request.getHeader(com.hyrrapp.config.CorrelationContext.HEADER_TRACEPARENT);
        com.hyrrapp.common.observability.correlation.W3CTraceContext traceContext =
                com.hyrrapp.common.observability.correlation.W3CTraceContext.parseOrGenerate(incomingTraceparent);

        com.hyrrapp.config.CorrelationContext.setContext(safeRequestId, safeCorrelationId, traceContext.getTraceId(), traceContext.getSpanId());

        response.setHeader(com.hyrrapp.config.CorrelationContext.HEADER_REQUEST_ID, safeRequestId);
        response.setHeader(com.hyrrapp.config.CorrelationContext.HEADER_CORRELATION_ID, safeCorrelationId);
        response.setHeader(com.hyrrapp.config.CorrelationContext.HEADER_TRACEPARENT, traceContext.toTraceparentHeader());

        String tenantIdHeader = request.getHeader(InternalTenantContext.HEADER_TENANT_ID);
        String tenantId = StringUtils.hasText(tenantIdHeader) ? tenantIdHeader.trim() : null;

        // 7. Extract Delegated End-User Identity
        String userIdHeader = request.getHeader(DelegatedUserContext.HEADER_USER_ID);
        String userNameHeader = request.getHeader(DelegatedUserContext.HEADER_AUTHENTICATED_USER);
        String userRolesHeader = request.getHeader(DelegatedUserContext.HEADER_USER_ROLES);
        DelegatedUserContext delegatedUser = DelegatedUserContext.fromHeaders(userIdHeader, userNameHeader, userRolesHeader, tenantId);
        if (delegatedUser != null) {
            DelegatedUserContext.set(delegatedUser);
        }

        InternalServiceAuthenticationToken authToken = new InternalServiceAuthenticationToken(callerService, tenantId, delegatedUser);
        SecurityContextHolder.getContext().setAuthentication(authToken);

        if (tenantId != null) {
            InternalTenantContext.setTenantId(tenantId);
        }

        try {
            filterChain.doFilter(request, response);
        } finally {
            DelegatedUserContext.clear();
            InternalTenantContext.clear();
            com.hyrrapp.config.CorrelationContext.clear();
        }
    }

    private void sendForbiddenResponse(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write("{\"error\":\"FORBIDDEN\",\"message\":\"" + message + "\"}");
    }
}
