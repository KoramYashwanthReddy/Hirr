package com.hyrrapp.modules.billing.matrix;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.company.entity.CompanyRole;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Public and authenticated REST controller exposing the canonical Feature Matrix
 * and real-time 4-tier feature access evaluation.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/billing/matrix")
@RequiredArgsConstructor
public class FeatureMatrixController {

    private final FeatureEntitlementMatrixService matrixService;

    /**
     * Retrieves all canonical feature matrix definitions.
     */
    @GetMapping
    public ResponseEntity<ApiResponse<List<FeatureMatrixItemDto>>> getAllFeatures() {
        List<FeatureMatrixItemDto> list = matrixService.getAllMatrixEntries();
        return ResponseEntity.ok(ApiResponse.success("Canonical feature matrix retrieved successfully", list));
    }

    /**
     * Retrieves features filtered by target audience (INDIVIDUAL_USER, COMPANY, PLATFORM).
     */
    @GetMapping("/audience/{audience}")
    public ResponseEntity<ApiResponse<List<FeatureMatrixItemDto>>> getFeaturesByAudience(
            @PathVariable PlanAudience audience
    ) {
        List<FeatureMatrixItemDto> list = matrixService.getEntriesByAudience(audience);
        return ResponseEntity.ok(ApiResponse.success("Audience feature matrix retrieved successfully", list));
    }

    /**
     * Retrieves a specific feature's specification.
     */
    @GetMapping("/features/{featureCode}")
    public ResponseEntity<ApiResponse<FeatureMatrixItemDto>> getFeatureSpec(
            @PathVariable String featureCode
    ) {
        return matrixService.getMatrixEntry(featureCode)
                .map(item -> ResponseEntity.ok(ApiResponse.success("Feature specification retrieved", item)))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /**
     * Retrieves permitted features for a given role and subscription plan tier.
     */
    @GetMapping("/role/{role}")
    public ResponseEntity<ApiResponse<List<FeatureMatrixItemDto>>> getFeaturesForRole(
            @PathVariable Role role,
            @RequestParam(required = false) CompanyRole companyRole,
            @RequestParam(required = false, defaultValue = "free") String plan
    ) {
        List<FeatureMatrixItemDto> list = matrixService.getEntriesForRoleAndTier(role, companyRole, plan);
        return ResponseEntity.ok(ApiResponse.success("Role feature matrix retrieved successfully", list));
    }

    /**
     * Real-time 4-tier access evaluation for the authenticated principal.
     */
    @GetMapping("/evaluate")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<FeatureAccessEvaluationDto>> evaluateCurrentPrincipalAccess(
            @RequestParam String featureCode,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long resourceOwnerId,
            @RequestParam(required = false) Long currentUsage
    ) {
        FeatureAccessEvaluationDto result = matrixService.evaluateAccessForCurrentPrincipal(
                featureCode,
                companyId,
                resourceOwnerId,
                currentUsage
        );
        return ResponseEntity.ok(ApiResponse.success("Feature access evaluated successfully", result));
    }
}
