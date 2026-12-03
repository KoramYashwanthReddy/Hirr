package com.hyrrapp.common.contract.iam;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Locale;

/** Resolves the existing authenticated principal into Module 04 contracts without becoming a new identity writer. */
@Service
public class CanonicalIdentityAuthorityService {
    public CanonicalIdentityDtos.AuthorityStatus authorityStatus() {
        return new CanonicalIdentityDtos.AuthorityStatus("core-user-auth", "CORE_APPLICATION", "READ_ONLY_COMPATIBILITY_RESOLVER", false,
                "Phase 01 is NO_GO; production identity authority activation is blocked until authority parity is verified.");
    }

    public CanonicalIdentityDtos.PrincipalView resolve(UserPrincipal principal) {
        if (principal == null || principal.getId() == null || principal.getRole() == null) {
            throw new IllegalStateException("Verified authenticated principal is required");
        }
        CanonicalSecurityContracts.IdentityStatus status = principal.isEnabled() && principal.isAccountNonLocked()
                ? CanonicalSecurityContracts.IdentityStatus.ACTIVE : CanonicalSecurityContracts.IdentityStatus.DISABLED;
        CanonicalSecurityContracts.IdentityRef identity = new CanonicalSecurityContracts.IdentityRef("CORE_APPLICATION",
                String.valueOf(principal.getId()), CanonicalSecurityContracts.IdentityType.HUMAN, status);
        CanonicalSecurityContracts.Principal canonical = new CanonicalSecurityContracts.Principal(identity, "EXISTING_SPRING_SECURITY",
                Instant.now(), null, "core-auth", CanonicalSecurityContracts.CURRENT_VERSION);
        return new CanonicalIdentityDtos.PrincipalView(canonical, principal.getRole().name(), category(principal), List.copyOf(principal.getSupportRoles()));
    }

    private String category(UserPrincipal principal) {
        String role = principal.getRole().name().toUpperCase(Locale.ROOT);
        if (role.contains("ADMIN") || role.equals("SUPER_ADMIN")) return "PLATFORM_OR_SYSTEM_ADMINISTRATION";
        if (role.startsWith("SUPPORT") || role.contains("SPECIALIST")) return "DOMAIN_ASSOCIATION";
        if (role.startsWith("COMPANY") || role.equals("RECRUITER") || role.equals("HIRING_MANAGER") || role.equals("INTERVIEWER")) return "COMPANY_ASSOCIATION";
        return "HUMAN_APPLICATION_USER";
    }
}
