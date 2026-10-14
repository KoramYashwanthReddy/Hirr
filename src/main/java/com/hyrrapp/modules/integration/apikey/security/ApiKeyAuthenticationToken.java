package com.hyrrapp.modules.integration.apikey.security;

import com.hyrrapp.modules.integration.apikey.entity.PlatformApiKey;
import com.hyrrapp.modules.integration.apikey.model.ApiKeyScopePermission;
import lombok.Getter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.Collection;
import java.util.stream.Collectors;

/**
 * Spring Security Authentication token representing an authenticated Platform API Key principal.
 */
@Getter
public class ApiKeyAuthenticationToken extends AbstractAuthenticationToken {

    private final PlatformApiKey apiKey;
    private final com.hyrrapp.modules.auth.security.UserPrincipal userPrincipal;
    private final String rawApiKey;

    public ApiKeyAuthenticationToken(PlatformApiKey apiKey, String rawApiKey) {
        this(apiKey, null, rawApiKey);
    }

    public ApiKeyAuthenticationToken(PlatformApiKey apiKey, com.hyrrapp.modules.auth.security.UserPrincipal userPrincipal, String rawApiKey) {
        super(mapAuthorities(apiKey, userPrincipal));
        this.apiKey = apiKey;
        this.userPrincipal = userPrincipal;
        this.rawApiKey = rawApiKey;
        setAuthenticated(true);
    }

    private static Collection<? extends GrantedAuthority> mapAuthorities(PlatformApiKey apiKey, com.hyrrapp.modules.auth.security.UserPrincipal userPrincipal) {
        java.util.Set<GrantedAuthority> authorities = new java.util.HashSet<>();
        if (apiKey != null && apiKey.getScopePermissions() != null) {
            apiKey.getScopePermissions().forEach(p -> authorities.add(new SimpleGrantedAuthority("SCOPE_" + p.name())));
        }
        if (userPrincipal != null && userPrincipal.getAuthorities() != null) {
            authorities.addAll(userPrincipal.getAuthorities());
        }
        return authorities;
    }

    @Override
    public Object getCredentials() {
        return rawApiKey;
    }

    @Override
    public Object getPrincipal() {
        return userPrincipal != null ? userPrincipal : apiKey;
    }

    @Override
    public String getName() {
        return "api-key:" + apiKey.getKeyIdentifier();
    }
}
