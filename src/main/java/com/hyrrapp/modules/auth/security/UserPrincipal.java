package com.hyrrapp.modules.auth.security;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Getter
@Builder
@AllArgsConstructor
public class UserPrincipal implements UserDetails {

    private final Long id;
    private final String firstName;
    private final String lastName;
    private final String email;

    @JsonIgnore
    private final String password;

    private final Role role;
    private final boolean enabled;
    private final Collection<? extends GrantedAuthority> authorities;

    public static UserPrincipal create(User user, List<CompanyMember> memberships) {
        Set<GrantedAuthority> authorities = new HashSet<>();

        if (user.getRole() != null) {
            authorities.add(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()));
        }

        if (memberships != null) {
            for (CompanyMember member : memberships) {
                if (member.getStatus() == CompanyMemberStatus.ACTIVE && member.getRole() != null) {
                    authorities.add(new SimpleGrantedAuthority("ROLE_" + member.getRole().name()));
                }
            }
        } else if (user.getCompanyMembers() != null) {
            try {
                for (CompanyMember member : user.getCompanyMembers()) {
                    if (member.getStatus() == CompanyMemberStatus.ACTIVE && member.getRole() != null) {
                        authorities.add(new SimpleGrantedAuthority("ROLE_" + member.getRole().name()));
                    }
                }
            } catch (Exception ignored) {
                // Ignore lazy initialization exceptions outside transactional context
            }
        }

        return UserPrincipal.builder()
                .id(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .email(user.getEmail())
                .password(user.getPassword())
                .role(user.getRole())
                .enabled(user.isEnabled())
                .authorities(authorities)
                .build();
    }

    public static UserPrincipal create(User user) {
        return create(user, null);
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
        return email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return enabled;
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
