package com.hyrrapp.common.communication;

import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * Spring Security Authentication token representing an authenticated internal service-to-service call.
 *
 * <p>Assigns both the baseline {@code ROLE_INTERNAL_SERVICE} authority and a caller-specific authority
 * (e.g. {@code ROLE_SERVICE_HYRRAPP_GATEWAY}) to facilitate fine-grained caller-to-receiver authorization.</p>
 */
public class InternalServiceAuthenticationToken extends AbstractAuthenticationToken {

    private final String callerService;
    private final String tenantId;
    private final DelegatedUserContext delegatedUserContext;

    public InternalServiceAuthenticationToken(String callerService, String tenantId) {
        this(callerService, tenantId, null, buildAuthorities(callerService));
    }

    public InternalServiceAuthenticationToken(String callerService, String tenantId, DelegatedUserContext delegatedUserContext) {
        this(callerService, tenantId, delegatedUserContext, buildAuthorities(callerService));
    }

    public InternalServiceAuthenticationToken(String callerService, String tenantId,
                                              DelegatedUserContext delegatedUserContext,
                                              Collection<? extends GrantedAuthority> authorities) {
        super(authorities);
        this.callerService = callerService;
        this.tenantId = tenantId;
        this.delegatedUserContext = delegatedUserContext;
        setAuthenticated(true);
    }

    private static List<GrantedAuthority> buildAuthorities(String callerService) {
        List<GrantedAuthority> list = new ArrayList<>();
        list.add(new SimpleGrantedAuthority("ROLE_INTERNAL_SERVICE"));
        if (callerService != null && !callerService.isBlank()) {
            String roleName = "ROLE_SERVICE_" + callerService.trim().toUpperCase().replaceAll("[^A-Z0-9_]", "_");
            list.add(new SimpleGrantedAuthority(roleName));
        }
        return Collections.unmodifiableList(list);
    }

    @Override
    public Object getCredentials() {
        return "[INTERNAL_SERVICE_AUTHENTICATED]";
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

    public DelegatedUserContext getDelegatedUserContext() {
        return delegatedUserContext;
    }

    public boolean hasDelegatedUser() {
        return delegatedUserContext != null;
    }
}
