package com.hyrrapp.common.contract.iam;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/** Resolves the existing authenticated principal into Module 04 contracts without becoming a new identity writer. */
@Service
@RequiredArgsConstructor
public class CanonicalIdentityAuthorityService {
    private final UserRepository users;

    public CanonicalIdentityDtos.AuthorityStatus authorityStatus() {
        return new CanonicalIdentityDtos.AuthorityStatus("core-user-auth", "CORE_APPLICATION", "READ_ONLY_COMPATIBILITY_RESOLVER", false,
                "Phase 01 is NO_GO; production identity authority activation is blocked until authority parity is verified.");
    }

    @Transactional(readOnly = true)
    public CanonicalIdentityDtos.PrincipalView resolve(UserPrincipal principal) {
        if (principal == null || principal.getId() == null || principal.getId() <= 0
                || !principal.isEnabled() || !principal.isAccountNonLocked()
                || !principal.isAccountNonExpired() || !principal.isCredentialsNonExpired()) {
            throw new AccessDeniedException("Verified active principal is required");
        }
        User user = users.findById(principal.getId())
                .orElseThrow(() -> new AccessDeniedException("Identity is no longer available"));
        if (!user.isEnabled() || !user.isActive() || user.isDeleted()
                || user.getRole() == null || user.getRole() != principal.getRole()
                || user.getCredentialVersion() != principal.getCredentialVersion()
                || user.getEmail() == null || principal.getEmail() == null
                || !user.getEmail().equalsIgnoreCase(principal.getEmail())
                || "LOCKED".equalsIgnoreCase(user.getStatus())
                || "SUSPENDED".equalsIgnoreCase(user.getStatus())
                || user.getAccountExpiryDate() != null
                    && user.getAccountExpiryDate().isBefore(java.time.LocalDate.now())) {
            throw new AccessDeniedException("Identity state has changed; authenticate again");
        }
        CanonicalSecurityContracts.IdentityRef identity = new CanonicalSecurityContracts.IdentityRef("CORE_APPLICATION",
                String.valueOf(user.getId()), CanonicalSecurityContracts.IdentityType.HUMAN,
                CanonicalSecurityContracts.IdentityStatus.ACTIVE);
        CanonicalSecurityContracts.Principal canonical = new CanonicalSecurityContracts.Principal(identity, "EXISTING_SPRING_SECURITY",
                null, null, "core-auth", CanonicalSecurityContracts.CURRENT_VERSION);
        return new CanonicalIdentityDtos.PrincipalView(canonical, user.getRole().name(), category(principal),
                principal.getSupportRoles() == null ? List.of() : List.copyOf(principal.getSupportRoles()));
    }

    private String category(UserPrincipal principal) {
        String role = principal.getRole().name().toUpperCase(Locale.ROOT);
        if (role.contains("ADMIN") || role.equals("SUPER_ADMIN")) return "PLATFORM_OR_SYSTEM_ADMINISTRATION";
        if (role.startsWith("SUPPORT") || role.contains("SPECIALIST")) return "DOMAIN_ASSOCIATION";
        if (role.startsWith("COMPANY") || role.equals("RECRUITER") || role.equals("HIRING_MANAGER") || role.equals("INTERVIEWER")) return "COMPANY_ASSOCIATION";
        return "HUMAN_APPLICATION_USER";
    }
}
