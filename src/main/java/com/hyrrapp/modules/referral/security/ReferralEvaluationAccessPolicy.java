package com.hyrrapp.modules.referral.security;

import com.hyrrapp.common.tenant.TenantContextDescriptor;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

/** Binds externally requested referral evaluations to the verified request identity. */
public final class ReferralEvaluationAccessPolicy {

    private ReferralEvaluationAccessPolicy() {
    }

    public static UserPrincipal requirePrincipal(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof UserPrincipal principal)
                || principal.getId() == null || !principal.isEnabled()
                || !principal.isAccountNonLocked() || !principal.isAccountNonExpired()
                || !principal.isCredentialsNonExpired()) {
            throw new AccessDeniedException("Active user authentication is required for referral evaluation");
        }
        return principal;
    }

    public static String requireOwnSubject(String suppliedId, UserPrincipal principal) {
        String verifiedId = principal.getId().toString();
        if (suppliedId != null && !suppliedId.isBlank() && !verifiedId.equals(suppliedId.trim())) {
            throw new AccessDeniedException("Referral evaluation subject must match the authenticated user");
        }
        return verifiedId;
    }

    public static Long verifiedCompany(Long suppliedCompanyId, UserPrincipal principal) {
        TenantContextDescriptor context = TenantContextHolder.getContext();
        Long verifiedId = context == null ? null : context.getTenantId();
        if (context != null && !principal.getId().equals(context.getUserId())) {
            throw new AccessDeniedException("Referral evaluation tenant identity mismatch");
        }
        if (suppliedCompanyId != null && !suppliedCompanyId.equals(verifiedId)) {
            throw new AccessDeniedException("Referral evaluation company requires verified tenant context");
        }
        return verifiedId;
    }
}
