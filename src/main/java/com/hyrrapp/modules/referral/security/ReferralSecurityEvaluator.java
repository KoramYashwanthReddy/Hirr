package com.hyrrapp.modules.referral.security;

import com.hyrrapp.modules.referral.model.ReferralPermission;
import com.hyrrapp.modules.referral.service.ReferralAuthorizationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/**
 * Spring Security SpEL expression evaluator bean ("referralSecurity") for Referral RBAC (Module 05).
 * Usage examples in @PreAuthorize:
 *   @PreAuthorize("@referralSecurity.hasPermission(authentication, 'REFERRAL_ADMINISTRATION_READ')")
 *   @PreAuthorize("@referralSecurity.hasCompanyPermission(authentication, 'REFERRAL_POLICY_MANAGE', #companyId)")
 *   @PreAuthorize("@referralSecurity.hasPersonalPermission(authentication, 'REFERRAL_SUBMISSION_OWN_READ', #ownerUserId, #companyId)")
 */
@Slf4j
@Component("referralSecurity")
@RequiredArgsConstructor
public class ReferralSecurityEvaluator {

    private final ReferralAuthorizationService authorizationService;

    public boolean hasPermission(Authentication authentication, String permissionName) {
        try {
            ReferralPermission permission = ReferralPermission.fromString(permissionName);
            return permission != null && authorizationService.hasPermission(authentication, permission);
        } catch (Exception e) {
            log.warn("Referral SpEL permission check failed for {}: {}", permissionName, e.getMessage());
            return false;
        }
    }

    public boolean hasCompanyPermission(Authentication authentication, String permissionName, Long companyId) {
        try {
            ReferralPermission permission = ReferralPermission.fromString(permissionName);
            return permission != null && authorizationService.hasCompanyPermission(authentication, permission, companyId);
        } catch (Exception e) {
            log.warn("Referral SpEL company permission check failed for {} in company {}: {}",
                    permissionName, companyId, e.getMessage());
            return false;
        }
    }

    public boolean hasPersonalPermission(
            Authentication authentication,
            String permissionName,
            Long resourceOwnerUserId,
            Long companyId) {
        try {
            ReferralPermission permission = ReferralPermission.fromString(permissionName);
            return permission != null
                    && authorizationService.hasPersonalPermission(authentication, permission, resourceOwnerUserId, companyId);
        } catch (Exception e) {
            log.warn("Referral SpEL personal ownership check failed for {} targeting owner {}: {}",
                    permissionName, resourceOwnerUserId, e.getMessage());
            return false;
        }
    }

    public boolean isPlatformAdmin(Authentication authentication) {
        return hasPermission(authentication, ReferralPermission.REFERRAL_ADMINISTRATION_READ.name());
    }
}

