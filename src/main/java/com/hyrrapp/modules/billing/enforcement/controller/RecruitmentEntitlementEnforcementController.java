package com.hyrrapp.modules.billing.enforcement.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.enforcement.dto.*;
import com.hyrrapp.modules.billing.enforcement.service.RecruitmentEntitlementEnforcementService;
import com.hyrrapp.modules.billing.security.EntitlementSecurityEvaluator;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequiredArgsConstructor
public class RecruitmentEntitlementEnforcementController {

    private final RecruitmentEntitlementEnforcementService enforcementService;
    private final EntitlementSecurityEvaluator entitlementSecurityEvaluator;
    private final CompanyMemberRepository companyMemberRepository;

    @PostMapping("/api/v1/entitlements/enforce/check")
    public ResponseEntity<ApiResponse<EnforcementDecisionDto>> checkEntitlement(
            @Valid @RequestBody CheckEntitlementRequest request
    ) {
        validateTenantAccess(request.getCompanyId());
        EnforcementDecisionDto decision = enforcementService.checkEntitlement(
                request.getCompanyId(),
                request.getFeatureKey(),
                request.getRequestedUnits(),
                request.getCorrelationId()
        );
        return ResponseEntity.ok(ApiResponse.success("Entitlement check evaluated", decision));
    }

    @PostMapping("/api/v1/entitlements/enforce/reserve")
    public ResponseEntity<ApiResponse<QuotaReservationResult>> reserveQuota(
            @Valid @RequestBody QuotaReservationRequest request
    ) {
        validateTenantAccess(request.getCompanyId());
        QuotaReservationResult result = enforcementService.reserveQuota(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Quota reserved successfully", result));
    }

    @PostMapping("/api/v1/entitlements/enforce/commit")
    public ResponseEntity<ApiResponse<QuotaReservationResult>> commitReservation(
            @Valid @RequestBody QuotaCommitRequest request
    ) {
        validateTenantAccess(request.getCompanyId());
        QuotaReservationResult result = enforcementService.commitReservation(request);
        return ResponseEntity.ok(ApiResponse.success("Quota reservation committed", result));
    }

    @PostMapping("/api/v1/entitlements/enforce/release")
    public ResponseEntity<ApiResponse<QuotaReservationResult>> releaseReservation(
            @Valid @RequestBody QuotaReleaseRequest request
    ) {
        validateTenantAccess(request.getCompanyId());
        QuotaReservationResult result = enforcementService.releaseReservation(request);
        return ResponseEntity.ok(ApiResponse.success("Quota reservation released", result));
    }

    @GetMapping("/api/v1/entitlements/enforce/usage")
    public ResponseEntity<ApiResponse<RecruitmentUsageSummaryDto>> getUsageSummary(
            @RequestParam(required = false) Long companyId
    ) {
        Long targetCompanyId = companyId;
        if (targetCompanyId == null) {
            User user = entitlementSecurityEvaluator.resolveCurrentUser();
            targetCompanyId = resolveUserCompanyId(user);
            if (targetCompanyId == null) {
                throw new AccessDeniedException("No company context available for current user");
            }
        } else {
            validateTenantAccess(targetCompanyId);
        }

        RecruitmentUsageSummaryDto summary = enforcementService.getCompanyUsageSummary(targetCompanyId);
        return ResponseEntity.ok(ApiResponse.success("Usage summary retrieved", summary));
    }

    @PostMapping("/api/v1/superadmin/entitlements/reconcile")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> reconcileExpiredReservations() {
        int reconciledCount = enforcementService.reconcileExpiredReservations();
        return ResponseEntity.ok(ApiResponse.success(
                "Expired reservation reconciliation completed",
                Map.of("reconciledCount", reconciledCount)
        ));
    }

    @GetMapping("/internal/v1/entitlements/enforce/check/{companyId}/{featureKey}")
    public ResponseEntity<ApiResponse<EnforcementDecisionDto>> internalCheckEntitlement(
            @PathVariable Long companyId,
            @PathVariable String featureKey,
            @RequestParam(defaultValue = "1") Long units,
            @RequestParam(required = false) String correlationId
    ) {
        EnforcementDecisionDto decision = enforcementService.checkEntitlement(
                companyId,
                featureKey,
                units,
                correlationId
        );
        return ResponseEntity.ok(ApiResponse.success("Internal entitlement check successful", decision));
    }

    private void validateTenantAccess(Long companyId) {
        User caller = entitlementSecurityEvaluator.resolveCurrentUser();
        if (caller == null) {
            throw new AccessDeniedException("Authentication required");
        }

        if (caller.getRole() == Role.SUPER_ADMIN || caller.getRole() == Role.SYSTEM_ADMIN || caller.getRole() == Role.ADMIN) {
            return; // Super admins and platform admins bypass tenant restrictions
        }

        boolean isMember = companyMemberRepository.findByCompanyIdAndUserId(companyId, caller.getId())
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .isPresent();

        if (!isMember) {
            log.warn("Access denied: User {} does not have active membership in company {}", caller.getId(), companyId);
            throw new AccessDeniedException("Access denied: Caller does not have access to company " + companyId);
        }
    }

    private Long resolveUserCompanyId(User user) {
        return companyMemberRepository.findByUserId(user.getId()).stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .map(m -> m.getCompany().getId())
                .findFirst()
                .orElse(null);
    }
}

