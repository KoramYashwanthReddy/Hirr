package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.modules.billing.catalog.FeatureCatalogEntryEntity;
import com.hyrrapp.modules.billing.catalog.FeatureCatalogEntryRepository;
import com.hyrrapp.modules.billing.catalog.FeatureDependencyValidationEngine;
import com.hyrrapp.modules.billing.catalog.SubscriptionFeatureCatalogService;
import com.hyrrapp.modules.billing.catalog.dto.DependencyValidationResult;
import com.hyrrapp.modules.billing.catalog.dto.FeatureCatalogDto;
import com.hyrrapp.modules.billing.dto.contract.RecruitmentEntitlementEvaluationContractDto;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.service.RecruitmentEntitlementEvaluationService;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.security.EntitlementSecurityEvaluator;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping
@RequiredArgsConstructor
public class RecruitmentEntitlementController {

    private final RecruitmentEntitlementEvaluationService entitlementService;
    private final FeatureDependencyValidationEngine dependencyEngine;
    private final FeatureCatalogEntryRepository catalogRepository;
    private final SubscriptionFeatureCatalogService catalogService;
    private final BillingOwnershipGuard billingOwnershipGuard;
    private final EntitlementSecurityEvaluator entitlementSecurityEvaluator;
    private final CompanyMemberRepository companyMemberRepository;

    @GetMapping({"/api/v1/entitlements/evaluate", "/api/v1/billing/entitlements/evaluate"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RecruitmentEntitlementEvaluationContractDto>> evaluateEntitlements(
            @RequestParam(value = "companyId", required = false) Long companyId,
            Authentication auth
    ) {
        Long targetCompanyId = companyId;
        if (targetCompanyId == null) {
            targetCompanyId = com.hyrrapp.common.tenant.TenantContextHolder.getTenantId();
        }
        if (targetCompanyId == null) {
            targetCompanyId = InternalTenantContext.getCompanyId();
        }
        if (targetCompanyId == null && auth != null) {
            User user = entitlementSecurityEvaluator.resolveCurrentUser();
            if (user != null) {
                targetCompanyId = companyMemberRepository.findByUserId(user.getId()).stream()
                        .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                        .map(m -> m.getCompany().getId())
                        .findFirst()
                        .orElse(null);
            }
        }

        if (targetCompanyId == null) {
            throw new AccessDeniedException("No company context could be resolved for entitlement evaluation");
        }

        // Enforce multi-tenant boundary authorization
        assertTenantAccess(auth, targetCompanyId);

        RecruitmentEntitlementEvaluationContractDto contract = entitlementService.evaluateCompanyEntitlements(targetCompanyId);
        return ResponseEntity.ok(ApiResponse.success("Recruitment entitlements evaluated successfully", contract));
    }

    @GetMapping("/internal/v1/entitlements/evaluate/{companyId}")
    public ResponseEntity<ApiResponse<RecruitmentEntitlementEvaluationContractDto>> evaluateEntitlementsInternal(
            @PathVariable("companyId") Long companyId
    ) {
        RecruitmentEntitlementEvaluationContractDto contract = entitlementService.evaluateCompanyEntitlements(companyId);
        return ResponseEntity.ok(ApiResponse.success("Internal recruitment entitlements evaluated successfully", contract));
    }

    @PostMapping("/api/v1/superadmin/subscription/catalog/validate-dependencies")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<DependencyValidationResult>> validateCatalogDependencies() {
        List<FeatureCatalogEntryEntity> allFeatures = catalogRepository.findAll();
        DependencyValidationResult result = dependencyEngine.validateFeatureGraph(allFeatures);
        return ResponseEntity.ok(ApiResponse.success("Catalog dependency graph validated", result));
    }

    @GetMapping("/api/v1/superadmin/subscription/catalog/dependencies/cascading")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<Set<String>>> getCascadingDependencies(@RequestParam("featureKey") String featureKey) {
        Map<String, FeatureCatalogDto> catalogMap = catalogService.listFeatures(null, null, null, null, null).stream()
                .collect(Collectors.toMap(FeatureCatalogDto::getFeatureKey, f -> f, (a, b) -> a));

        Set<String> cascading = dependencyEngine.resolveCascadingDependencies(featureKey, catalogMap);
        return ResponseEntity.ok(ApiResponse.success("Cascading dependencies resolved", cascading));
    }

    @GetMapping("/api/v1/superadmin/subscription/catalog/dependencies/dependents")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<Set<String>>> getDependents(
            @RequestParam("featureKey") String featureKey,
            @RequestParam("selectedFeatures") List<String> selectedFeatures
    ) {
        Map<String, FeatureCatalogDto> catalogMap = catalogService.listFeatures(null, null, null, null, null).stream()
                .collect(Collectors.toMap(FeatureCatalogDto::getFeatureKey, f -> f, (a, b) -> a));

        Set<String> dependents = dependencyEngine.resolveDependents(featureKey, selectedFeatures, catalogMap);
        return ResponseEntity.ok(ApiResponse.success("Dependent features resolved", dependents));
    }

    private void assertTenantAccess(Authentication auth, Long requestedCompanyId) {
        Long callerTenant = InternalTenantContext.getCompanyId();
        if (callerTenant != null && !callerTenant.equals(requestedCompanyId)) {
            log.warn("Blocked cross-tenant entitlement query: callerTenant={}, targetCompanyId={}", callerTenant, requestedCompanyId);
            throw new org.springframework.security.access.AccessDeniedException("Cross-tenant entitlement query prohibited");
        }

        if (auth != null) {
            boolean isSuperAdmin = auth.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN") || a.getAuthority().equals("ROLE_ADMIN"));
            if (!isSuperAdmin) {
                try {
                    billingOwnershipGuard.assertCompanyAccess(auth, requestedCompanyId);
                } catch (Exception e) {
                    log.warn("assertCompanyAccess rejected principal {} for companyId {}", auth.getName(), requestedCompanyId);
                    throw new org.springframework.security.access.AccessDeniedException("Unauthorized company entitlement access: " + e.getMessage());
                }
            }
        }
    }
}

