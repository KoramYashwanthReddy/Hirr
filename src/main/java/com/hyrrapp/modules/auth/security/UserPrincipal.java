package com.hyrrapp.modules.auth.security;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.support.identity.entity.SupportAssignmentStatus;
import com.hyrrapp.modules.support.identity.entity.SupportRoleAssignmentEntity;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.Collections;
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
    @Builder.Default
    private final long credentialVersion = 0;
    private final boolean enabled;
    @Builder.Default
    private final boolean accountNonExpired = true;
    @Builder.Default
    private final boolean accountNonLocked = true;
    private final Collection<? extends GrantedAuthority> authorities;
    @Builder.Default
    private final Set<String> supportRoles = new HashSet<>();

    public UserPrincipal(Long id, String firstName, String lastName, String email, String password, Role role, boolean enabled, Collection<? extends GrantedAuthority> authorities) {
        this(id, firstName, lastName, email, password, role, 0, enabled, true, true, authorities, Collections.emptySet());
    }

    public static UserPrincipal create(User user, List<CompanyMember> memberships, List<SupportRoleAssignmentEntity> supportRoleAssignments) {
        return create(user, memberships, supportRoleAssignments, true);
    }

    /**
     * Builds the principal while incorporating the durable IAM lock state.
     * The existing overload remains the compatibility path for callers that
     * only have the User aggregate available.
     */
    public static UserPrincipal create(User user, List<CompanyMember> memberships,
                                       List<SupportRoleAssignmentEntity> supportRoleAssignments,
                                       boolean securityProfileNonLocked) {
        Set<GrantedAuthority> authorities = new HashSet<>();
        Set<String> activeSupportRoles = new HashSet<>();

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

        if (supportRoleAssignments != null) {
            java.time.LocalDateTime now = java.time.LocalDateTime.now();
            for (SupportRoleAssignmentEntity assignment : supportRoleAssignments) {
                if (assignment.getStatus() == SupportAssignmentStatus.ACTIVE && assignment.getSupportRole() != null) {
                    if (assignment.getExpiresAt() == null || assignment.getExpiresAt().isAfter(now)) {
                        String roleName = assignment.getSupportRole().name();
                        authorities.add(new SimpleGrantedAuthority("ROLE_" + roleName));
                        activeSupportRoles.add(roleName);
                    }
                }
            }
        }

        boolean accountNonExpired = user.getAccountExpiryDate() == null
                || !user.getAccountExpiryDate().isBefore(java.time.LocalDate.now());
        boolean accountNonLocked = user.isActive()
                && !user.isDeleted()
                && !"LOCKED".equalsIgnoreCase(user.getStatus())
                && !"SUSPENDED".equalsIgnoreCase(user.getStatus())
                && securityProfileNonLocked;

        return UserPrincipal.builder()
                .id(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .email(user.getEmail())
                .password(user.getPassword())
                .role(user.getRole())
                .credentialVersion(user.getCredentialVersion())
                .enabled(user.isEnabled())
                .accountNonExpired(accountNonExpired)
                .accountNonLocked(accountNonLocked)
                .authorities(authorities)
                .supportRoles(activeSupportRoles)
                .build();
    }

    public static UserPrincipal create(User user, List<CompanyMember> memberships) {
        return create(user, memberships, null);
    }

    public static UserPrincipal create(User user) {
        return create(user, null, null);
    }

    /** A request-local copy whose authorities reflect the verified tenant. */
    public UserPrincipal withAuthorities(Collection<? extends GrantedAuthority> scopedAuthorities) {
        return new UserPrincipal(id, firstName, lastName, email, password, role,
                credentialVersion, enabled, accountNonExpired, accountNonLocked,
                List.copyOf(scopedAuthorities), supportRoles);
    }

    public boolean hasSupportRole(String supportRoleName) {
        if (supportRoleName == null || supportRoles == null) {
            return false;
        }
        return supportRoles.contains(supportRoleName.toUpperCase());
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
        return accountNonExpired;
    }

    @Override
    public boolean isAccountNonLocked() {
        return accountNonLocked;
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
