package com.hyrrapp.billing.security;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * Authoritative principal representation for authenticated requests in Billing Service.
 */
@Getter
@AllArgsConstructor
@Builder
public class BillingPrincipal implements UserDetails {

    private final Long userId;
    private final String email;
    private final String role;
    private final Long companyId;

    public boolean isPlatformAdmin() {
        if (role == null) {
            return false;
        }
        String normalized = role.toUpperCase();
        return normalized.contains("ADMIN") || normalized.contains("SUPER_ADMIN");
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        if (role == null) {
            return List.of(new SimpleGrantedAuthority("ROLE_USER"));
        }
        String normalizedRole = role.startsWith("ROLE_") ? role : "ROLE_" + role.toUpperCase();
        return List.of(new SimpleGrantedAuthority(normalizedRole));
    }

    @Override
    public String getPassword() {
        return null;
    }

    @Override
    public String getUsername() {
        return email != null ? email : (userId != null ? userId.toString() : "anonymous");
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }
}

