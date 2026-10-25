package com.hyrrapp.modules.billing.security;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.dto.EntitlementResolutionSummaryDto;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.exception.FeatureNotEntitledException;
import com.hyrrapp.modules.billing.exception.UsageLimitExceededException;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * Enterprise Entitlement Security Evaluator.
 * Exposes methods for SpEL expressions in {@code @PreAuthorize("@entitlementSecurity.hasCandidateEntitlement('AI_RESUME_INSIGHTS')")},
 * declarative {@code @RequireEntitlement} aspect enforcement, and programmatic service-level entitlement checks.
 */
@Slf4j
@Service("entitlementSecurity")
@RequiredArgsConstructor
public class EntitlementSecurityEvaluator {

    private final UserRepository userRepository;
    private final BillingAccountRepository billingAccountRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository planRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final EntitlementEvaluationService evaluationService;

    private static final Set<String> CANDIDATE_FEATURES = Set.of(
            "BASIC_APPLICATIONS",
            "PUBLIC_PROFILE",
            "PROFILE_MANAGEMENT",
            "PROFILE_ANALYTICS_BASIC",
            "PROFILE_OPTIMIZATION_BASIC",
            "AI_RESUME_INSIGHTS",
            "UNLIMITED_RECRUITER_MESSAGING",
            "PROFILE_VIEW_INSIGHTS",
            "RESUME_PARSING",
            "PROFILE_ANALYTICS_ADVANCED",
            "PROFILE_OPTIMIZATION_ADVANCED",
            "PROFILE_INSIGHTS_EXTENDED",
            "CAREER_COACH",
            "DIRECT_HIRING_MANAGER_INTRO",
            "PRIORITY_APPLICATION",
            "FEATURED_PROFILE_BADGE"
    );

    /**
     * Resolves the authenticated user principal from the Spring Security context.
     */
    public User resolveCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth.getName() == null || "anonymousUser".equals(auth.getName())) {
            throw new UnauthorizedException("Authentication is required to access subscription features");
        }
        return userRepository.findByEmail(auth.getName().trim().toLowerCase())
                .orElseThrow(() -> new UnauthorizedException("Authenticated user credentials are no longer valid"));
    }

    /**
     * Checks if the principal has entitlement to the specified feature.
     * Automatically routes to candidate subscription or company subscription based on feature audience.
     */
    @Transactional(readOnly = true)
    public boolean hasEntitlement(String featureCode) {
        if (featureCode == null || featureCode.isBlank()) {
            return false;
        }
        try {
            User user = resolveCurrentUser();
            if (!user.isEnabled()) return false;

            // 1. Administrative permission independently authorizes platform admins
            if (isPlatformAdmin(user)) {
                return true;
            }

            // 2. Route by feature audience
            if (isCandidateFeature(featureCode)) {
                return hasCandidateEntitlement(featureCode);
            } else {
                return hasCompanyEntitlement(featureCode);
            }
        } catch (UnauthorizedException e) {
            throw e;
        } catch (Exception e) {
            log.debug("Entitlement check failed with error: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Evaluates entitlement specifically against the caller's individual candidate subscription.
     */
    @Transactional(readOnly = true)
    public boolean hasCandidateEntitlement(String featureCode) {
        if (featureCode == null || featureCode.isBlank()) return false;
        User user = resolveCurrentUser();
        if (!user.isEnabled()) return false;

        if (isPlatformAdmin(user)) {
            return true;
        }

        Optional<BillingAccountEntity> accountOpt = billingAccountRepository
                .findByUserIdAndAccountType(user.getId(), BillingAccountType.INDIVIDUAL);
        if (accountOpt.isEmpty()) {
            // Free tier baseline
            return isDefaultFreeFeature(featureCode, PlanAudience.INDIVIDUAL_USER);
        }

        return evaluationService.hasCapability(accountOpt.get().getId(), featureCode);
    }

    /**
     * Evaluates entitlement against a specific company's subscription.
     * CRITICAL: First validates company membership so user subscriptions never bypass tenant isolation!
     */
    @Transactional(readOnly = true)
    public boolean hasCompanyEntitlement(Long companyId, String featureCode) {
        if (companyId == null || featureCode == null || featureCode.isBlank()) return false;
        User user = resolveCurrentUser();
        if (!user.isEnabled()) return false;

        // Platform admins have universal oversight
        if (isPlatformAdmin(user)) {
            return true;
        }

        // Validate active membership
        boolean isMember = companyMemberRepository.findByCompanyIdAndUserId(companyId, user.getId())
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .isPresent();
        if (!isMember) {
            log.warn("Security check failed: User {} is not an active member of company {}", user.getId(), companyId);
            return false;
        }

        Optional<BillingAccountEntity> accountOpt = billingAccountRepository
                .findByCompanyIdAndAccountType(companyId, BillingAccountType.COMPANY);
        if (accountOpt.isEmpty()) {
            return isDefaultFreeFeature(featureCode, PlanAudience.COMPANY);
        }

        return evaluationService.hasCapability(accountOpt.get().getId(), featureCode);
    }

    /**
     * Evaluates company entitlement using the user's active company membership.
     */
    @Transactional(readOnly = true)
    public boolean hasCompanyEntitlement(String featureCode) {
        User user = resolveCurrentUser();
        if (isPlatformAdmin(user)) return true;

        List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId());
        for (CompanyMember cm : memberships) {
            if (cm.getStatus() == CompanyMemberStatus.ACTIVE && cm.getCompany() != null) {
                if (hasCompanyEntitlement(cm.getCompany().getId(), featureCode)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Programmatically enforces feature access. Throws FeatureNotEntitledException if denied.
     */
    @Transactional(readOnly = true)
    public void enforceEntitlement(String featureCode) {
        if (!hasEntitlement(featureCode)) {
            throw new FeatureNotEntitledException(
                    featureCode,
                    null,
                    "Access denied: Feature '" + featureCode + "' requires a Pro or Premium subscription. Upgrade your plan to unlock."
            );
        }
    }

    /**
     * Programmatically enforces candidate feature access.
     */
    @Transactional(readOnly = true)
    public void enforceCandidateEntitlement(String featureCode) {
        if (!hasCandidateEntitlement(featureCode)) {
            throw new FeatureNotEntitledException(
                    featureCode,
                    null,
                    "Access denied: Candidate feature '" + featureCode + "' requires an active Candidate Pro or Premium subscription."
            );
        }
    }

    /**
     * Programmatically enforces company feature access with tenant isolation.
     */
    @Transactional(readOnly = true)
    public void enforceCompanyEntitlement(Long companyId, String featureCode) {
        User user = resolveCurrentUser();
        if (!isPlatformAdmin(user)) {
            boolean isMember = companyMemberRepository.findByCompanyIdAndUserId(companyId, user.getId())
                    .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                    .isPresent();
            if (!isMember) {
                throw new AccessDeniedException("Access denied: You are not an active member of this organization.");
            }
        }

        if (!hasCompanyEntitlement(companyId, featureCode)) {
            throw new FeatureNotEntitledException(
                    featureCode,
                    null,
                    "Access denied: Feature '" + featureCode + "' requires an active Company Pro or Enterprise subscription."
            );
        }
    }

    /**
     * Programmatically enforces usage quota limits.
     */
    @Transactional(readOnly = true)
    public void enforceQuota(String featureCode, long currentUsage) {
        User user = resolveCurrentUser();
        if (isPlatformAdmin(user)) return;

        Long accountId = resolveTargetBillingAccountId(user, isCandidateFeature(featureCode) ? null : resolveUserCompanyId(user));
        evaluationService.enforceQuota(accountId, featureCode, currentUsage);
    }

    /**
     * Answers the 6 core entitlement questions for the current principal.
     */
    @Transactional(readOnly = true)
    public EntitlementResolutionSummaryDto resolveEntitlementsForCurrentPrincipal(Long targetCompanyId, PlanAudience targetAudience) {
        User user = resolveCurrentUser();
        boolean isAdmin = isPlatformAdmin(user);

        PlanAudience audience = targetAudience != null ? targetAudience
                : (targetCompanyId != null ? PlanAudience.COMPANY : PlanAudience.INDIVIDUAL_USER);

        Long effectiveCompanyId = null;
        BillingAccountEntity account = null;

        if (audience == PlanAudience.COMPANY) {
            effectiveCompanyId = targetCompanyId != null ? targetCompanyId : resolveUserCompanyId(user);
            if (effectiveCompanyId != null) {
                if (!isAdmin) {
                    boolean isMember = companyMemberRepository.findByCompanyIdAndUserId(effectiveCompanyId, user.getId())
                            .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                            .isPresent();
                    if (!isMember) {
                        throw new AccessDeniedException("Access denied: Not an active member of the requested company.");
                    }
                }
                account = billingAccountRepository.findByCompanyIdAndAccountType(effectiveCompanyId, BillingAccountType.COMPANY).orElse(null);
            }
        } else {
            account = billingAccountRepository.findByUserIdAndAccountType(user.getId(), BillingAccountType.INDIVIDUAL).orElse(null);
        }

        Long accountId = account != null ? account.getId() : null;
        Optional<SubscriptionEntity> subOpt = accountId != null
                ? subscriptionRepository.findActiveByBillingAccountId(accountId)
                : Optional.empty();

        String planCode = "FREE";
        String planName = "Free Member Tier";
        Long planId = null;
        Long planVersionId = null;
        SubscriptionStatus status = SubscriptionStatus.EXPIRED;
        boolean isEligible = false;

        if (subOpt.isPresent()) {
            SubscriptionEntity sub = subOpt.get();
            status = sub.getStatus();
            planId = sub.getPlanId();
            planVersionId = sub.getPlanVersionId();
            Optional<SubscriptionPlanEntity> planOpt = planRepository.findById(planId);
            if (planOpt.isPresent()) {
                planCode = planOpt.get().getCode();
                planName = planOpt.get().getName();
            }
            isEligible = status == SubscriptionStatus.ACTIVE || status == SubscriptionStatus.TRIALING
                    || status == SubscriptionStatus.CANCEL_SCHEDULED || status == SubscriptionStatus.IN_GRACE_PERIOD;
        }

        Map<String, Boolean> featuresIncluded = new LinkedHashMap<>();
        Map<String, Long> limits = new LinkedHashMap<>();

        List<String> featureKeys = audience == PlanAudience.INDIVIDUAL_USER
                ? new ArrayList<>(CANDIDATE_FEATURES)
                : List.of("JOB_POSTINGS", "RECRUITER_SEATS", "RESUME_EXPORTS", "CANDIDATE_SEARCH",
                "AI_MATCHING", "ADVANCED_ANALYTICS", "COMPANY_ANALYTICS_ADVANCED", "RECRUITER_DISCOVERY_ADVANCED",
                "WORKSPACE_FEATURES_ADVANCED", "BULK_MESSAGING", "CUSTOM_BRANDING", "API_ACCESS",
                "DEDICATED_SUPPORT", "AUTOMATION_WORKFLOWS", "RESUME_PARSING", "INTERVIEW_EVALUATION");

        for (String feat : featureKeys) {
            if (isAdmin) {
                featuresIncluded.put(feat, true);
            } else if (accountId != null) {
                featuresIncluded.put(feat, evaluationService.hasCapability(accountId, feat));
            } else {
                featuresIncluded.put(feat, isDefaultFreeFeature(feat, audience));
            }
        }

        if (audience == PlanAudience.COMPANY) {
            limits.put("JOB_POSTINGS", accountId != null ? evaluationService.getNumericLimit(accountId, "JOB_POSTINGS") : 5L);
            limits.put("RECRUITER_SEATS", accountId != null ? evaluationService.getNumericLimit(accountId, "RECRUITER_SEATS") : 1L);
            limits.put("RESUME_EXPORTS", accountId != null ? evaluationService.getNumericLimit(accountId, "RESUME_EXPORTS") : 2L);
        }

        return EntitlementResolutionSummaryDto.builder()
                .userId(user.getId())
                .companyId(effectiveCompanyId)
                .billingAccountId(accountId)
                .audience(audience)
                .planId(planId)
                .planCode(planCode)
                .planName(planName)
                .planVersionId(planVersionId)
                .featuresIncluded(featuresIncluded)
                .subscriptionStatus(status)
                .eligibleForPaidFeatures(isEligible || isAdmin)
                .eligibilityReason(isAdmin ? "ADMINISTRATIVE_ACCESS" : (isEligible ? "ACTIVE_SUBSCRIPTION" : "INACTIVE_OR_EXPIRED"))
                .entitlementScope(isAdmin ? "PLATFORM_ADMIN" : (audience == PlanAudience.COMPANY ? "COMPANY" : "INDIVIDUAL"))
                .administrativeBypass(isAdmin)
                .numericLimits(limits)
                .currentUsage(Map.of())
                .build();
    }

    public boolean isPlatformAdmin(User user) {
        return user != null && (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN);
    }

    public boolean isCandidateFeature(String featureCode) {
        if (featureCode == null) return false;
        return CANDIDATE_FEATURES.contains(featureCode.trim().toUpperCase());
    }

    private boolean isDefaultFreeFeature(String featureCode, PlanAudience audience) {
        if (audience == PlanAudience.INDIVIDUAL_USER) {
            return "BASIC_APPLICATIONS".equalsIgnoreCase(featureCode)
                    || "PUBLIC_PROFILE".equalsIgnoreCase(featureCode)
                    || "PROFILE_MANAGEMENT".equalsIgnoreCase(featureCode)
                    || "PROFILE_ANALYTICS_BASIC".equalsIgnoreCase(featureCode)
                    || "PROFILE_OPTIMIZATION_BASIC".equalsIgnoreCase(featureCode);
        } else if (audience == PlanAudience.COMPANY) {
            return "INTERVIEW_EVALUATION".equalsIgnoreCase(featureCode);
        }
        return false;
    }

    private Long resolveUserCompanyId(User user) {
        List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId());
        for (CompanyMember cm : memberships) {
            if (cm.getStatus() == CompanyMemberStatus.ACTIVE && cm.getCompany() != null) {
                return cm.getCompany().getId();
            }
        }
        return null;
    }

    private Long resolveTargetBillingAccountId(User user, Long companyId) {
        if (companyId != null) {
            return billingAccountRepository.findByCompanyIdAndAccountType(companyId, BillingAccountType.COMPANY)
                    .map(BillingAccountEntity::getId)
                    .orElse(null);
        }
        return billingAccountRepository.findByUserIdAndAccountType(user.getId(), BillingAccountType.INDIVIDUAL)
                .map(BillingAccountEntity::getId)
                .orElse(null);
    }
}
