package com.hyrrapp.common.communication;

import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

/**
 * Spring Security Authentication token representing an authenticated internal service-to-service call.
 */
public class InternalServiceAuthenticationToken extends AbstractAuthenticationToken {

    private final String callerService;
    private final String tenantId;

    public InternalServiceAuthenticationToken(String callerService, String tenantId) {
        super(List.of(new SimpleGrantedAuthority("ROLE_INTERNAL_SERVICE")));
        this.callerService = callerService;
        this.tenantId = tenantId;
        setAuthenticated(true);
    }

    @Override
    public Object getCredentials() {
        return "[INTERNAL_SERVICE_KEY]";
    }

    @Override
    public Object getPrincipal() {
        return callerService;
    }

    public String getCallerService() {
        return callerService;
    }

    public String getTenantId() {
        return tenantId;
    }
}
