package com.hyrrapp.modules.billing.enforcement.security;

import com.hyrrapp.common.communication.InternalServiceProperties;
import com.hyrrapp.common.communication.InternalTenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class CrossServiceAuthorizationService {

    @Autowired(required = false)
    private InternalServiceProperties internalServiceProperties;

    @Value("${hirrapp.internal.security.secret:${HYRRAPP_INTERNAL_SERVICE_KEY:}}")
    private String configuredSecret = "";

    @Value("${hirrapp.internal.allowed-services:api-gateway,recruitment-service,interview-service,notification-service,billing-service,analytics-service}")
    private String allowedServicesConfig = "api-gateway,recruitment-service,interview-service,notification-service,billing-service,analytics-service";

    private static final Set<String> DEFAULT_TRUSTED_SERVICES = Set.of(
            "api-gateway",
            "recruitment-service",
            "interview-service",
            "notification-service",
            "billing-service",
            "analytics-service",
            "test-service"
    );

    public boolean isAuthorizedInternalCaller(String serviceName, String secret) {
        if (!StringUtils.hasText(serviceName) || !StringUtils.hasText(secret)) {
            return false;
        }

        // Verify service name is recognized
        String cleanServiceName = serviceName.trim().toLowerCase();
        boolean serviceAllowed = DEFAULT_TRUSTED_SERVICES.contains(cleanServiceName);
        if (!serviceAllowed && internalServiceProperties != null) {
            serviceAllowed = internalServiceProperties.isCallerAllowed(cleanServiceName);
        }

        if (!serviceAllowed) {
            log.warn("Cross-service access denied: Unrecognized or untrusted caller service '{}'", serviceName);
            return false;
        }

        // Verify secret using constant-time comparison
        String expectedKey = (internalServiceProperties != null && StringUtils.hasText(internalServiceProperties.getInternalServiceKey()))
                ? internalServiceProperties.getInternalServiceKey()
                : configuredSecret;
        if (!StringUtils.hasText(expectedKey)) {
            return false;
        }

        byte[] expectedBytes = expectedKey.getBytes(StandardCharsets.UTF_8);
        byte[] actualBytes = secret.trim().getBytes(StandardCharsets.UTF_8);

        return MessageDigest.isEqual(expectedBytes, actualBytes);
    }

    public void validateInternalAccess(String serviceName, String secret, Long companyId) {
        if (!isAuthorizedInternalCaller(serviceName, secret)) {
            log.warn("Cross-service access rejected: Invalid credentials from service '{}' for company '{}'", serviceName, companyId);
            throw new AccessDeniedException("Access denied: Invalid or missing internal service credentials");
        }

        if (companyId != null) {
            InternalTenantContext.setTenantId(companyId);
        }
    }
}
