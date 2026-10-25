package com.hyrrapp.recommendation.security;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

@Getter
@Builder
@AllArgsConstructor
public class RecommendationPrincipal implements UserDetails {

    private final Long id;
    private final String email;
    private final String firstName;
    private final String lastName;

    @JsonIgnore
    private final String password;

    private final String role;
    private final Long companyId;
    private final boolean enabled;
    private final Collection<? extends GrantedAuthority> authorities;

    public static RecommendationPrincipal of(Long id, String email, String role, Long companyId) {
        String safeRole = role != null ? role.toUpperCase() : "USER";
        List<GrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("ROLE_" + safeRole));
        return RecommendationPrincipal.builder()
                .id(id)
                .email(email)
                .firstName("User")
                .lastName(String.valueOf(id))
                .role(safeRole)
                .companyId(companyId)
                .enabled(true)
                .authorities(authorities)
                .build();
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return email != null ? email : (id != null ? String.valueOf(id) : "");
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
        return enabled;
    }
}
