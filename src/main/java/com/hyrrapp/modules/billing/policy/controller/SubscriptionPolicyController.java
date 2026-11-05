package com.hyrrapp.modules.billing.policy.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.policy.dto.*;
import com.hyrrapp.modules.billing.policy.entity.CompanyPolicyOverrideAuditEntity;
import com.hyrrapp.modules.billing.policy.enums.PolicyCategory;
import com.hyrrapp.modules.billing.policy.service.SubscriptionAwarePolicyService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/v1/billing/policies")
@RequiredArgsConstructor
@Slf4j
public class SubscriptionPolicyController {

    private final SubscriptionAwarePolicyService policyService;
    private final CompanyMemberRepository companyMemberRepository;

    /**
     * Universal endpoint for evaluating policy decisions across feature availability,
     * notification eligibility, recommendation eligibility, and company overrides.
     */
    @PostMapping("/evaluate")
    public ResponseEntity<ApiResponse<PolicyEvaluationResult>> evaluatePolicy(
            @Valid @RequestBody PolicyEvaluationRequest request,
            @AuthenticationPrincipal User currentUser
    ) {
        // Enforce tenant boundary unless Super Admin
        validateCompanyAccess(request.getCompanyId(), currentUser, false);

        PolicyEvaluationResult result = policyService.evaluatePolicy(request);
        return ResponseEntity.ok(ApiResponse.success("Policy evaluation completed", result));
    }

    /**
     * Retrieves the complete feature eligibility, notification eligibility, recommendation eligibility,
     * and active company policy overrides for an organization.
     */
    @GetMapping("/companies/{companyId}/eligibility")
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'RECRUITER', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<CompanyEligibilitySummaryDto>> getCompanyEligibility(
            @PathVariable Long companyId,
            @RequestParam(required = false) String correlationId,
            @AuthenticationPrincipal User currentUser
    ) {
        validateCompanyAccess(companyId, currentUser, false);

        CompanyEligibilitySummaryDto summary = policyService.getCompanyEligibilitySummary(companyId, correlationId);
        return ResponseEntity.ok(ApiResponse.success("Company eligibility summary retrieved", summary));
    }

    /**
     * Retrieves all active company policy overrides for an organization.
     */
    @GetMapping("/companies/{companyId}/overrides")
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<CompanyPolicyOverrideDto>>> getCompanyOverrides(
            @PathVariable Long companyId,
            @AuthenticationPrincipal User currentUser
    ) {
        validateCompanyAccess(companyId, currentUser, true);

        List<CompanyPolicyOverrideDto> overrides = policyService.getCompanyOverrides(companyId);
        return ResponseEntity.ok(ApiResponse.success("Company policy overrides retrieved", overrides));
    }

    /**
     * Creates or updates a company policy override.
     * Note: Enforces that company can only restrict or customize entitled capabilities.
     * Attempting to enable unentitled features fails closed.
     */
    @PutMapping("/companies/{companyId}/overrides")
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<CompanyPolicyOverrideDto>> setCompanyOverride(
            @PathVariable Long companyId,
            @Valid @RequestBody CompanyPolicyOverrideRequest request,
            @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId,
            @AuthenticationPrincipal User currentUser
    ) {
        validateCompanyAccess(companyId, currentUser, true);

        String actor = currentUser != null ? currentUser.getEmail() : "SYSTEM";
        CompanyPolicyOverrideDto saved = policyService.setCompanyPolicyOverride(companyId, request, actor, correlationId);
        return ResponseEntity.ok(ApiResponse.success("Company policy override applied successfully", saved));
    }

    /**
     * Deletes a company policy override, restoring the default entitlement behavior defined by the subscription plan.
     */
    @DeleteMapping("/companies/{companyId}/overrides/{featureKey}")
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> removeCompanyOverride(
            @PathVariable Long companyId,
            @PathVariable String featureKey,
            @RequestParam(required = false, defaultValue = "COMPANY_POLICY") PolicyCategory category,
            @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId,
            @AuthenticationPrincipal User currentUser
    ) {
        validateCompanyAccess(companyId, currentUser, true);

        String actor = currentUser != null ? currentUser.getEmail() : "SYSTEM";
        policyService.removeCompanyPolicyOverride(companyId, featureKey, category, actor, correlationId);
        return ResponseEntity.ok(ApiResponse.success("Company policy override removed; reverted to plan defaults", null));
    }

    /**
     * Retrieves the audit lineage of company policy overrides.
     */
    @GetMapping("/companies/{companyId}/audits")
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<CompanyPolicyOverrideAuditEntity>>> getCompanyOverrideAudits(
            @PathVariable Long companyId,
            @AuthenticationPrincipal User currentUser
    ) {
        validateCompanyAccess(companyId, currentUser, true);

        List<CompanyPolicyOverrideAuditEntity> audits = policyService.getCompanyOverrideAudits(companyId);
        return ResponseEntity.ok(ApiResponse.success("Policy override audit history retrieved", audits));
    }

    // =========================================================================
    // Security Helper
    // =========================================================================

    private void validateCompanyAccess(Long companyId, User currentUser, boolean requireAdmin) {
        if (currentUser == null) {
            throw new AccessDeniedException("Authentication required for policy evaluation");
        }
        if (currentUser.getRole() == Role.SUPER_ADMIN) {
            return; // Super admin has global cross-tenant visibility
        }

        Optional<CompanyMember> membershipOpt = companyMemberRepository.findByCompanyIdAndUserId(companyId, currentUser.getId());
        if (membershipOpt.isEmpty() || membershipOpt.get().getStatus() != CompanyMemberStatus.ACTIVE) {
            log.warn("Access denied: User {} has no active membership in company {}", currentUser.getId(), companyId);
            throw new AccessDeniedException("Access denied: Not an active member of company " + companyId);
        }

        if (requireAdmin) {
            CompanyMember member = membershipOpt.get();
            if (member.getRole() != CompanyRole.COMPANY_ADMIN && member.getRole() != CompanyRole.COMPANY_OWNER) {
                log.warn("Access denied: User {} lacks admin privileges in company {}", currentUser.getId(), companyId);
                throw new AccessDeniedException("Access denied: Company administrator privileges required");
            }
        }
    }
}
