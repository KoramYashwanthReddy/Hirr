package com.hyrrapp.search.readiness;

import com.hyrrapp.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Administrative controller for HUSP enterprise acceptance and production readiness certification.
 * Restricted strictly to platform administrators (ROLE_ADMIN, ROLE_SUPERADMIN, ROLE_SUPER_ADMIN).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/admin/readiness")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN')")
public class EnterpriseAcceptanceAdminController {

    private final EnterpriseAcceptanceService acceptanceService;

    /**
     * Retrieves the latest enterprise acceptance assessment and production readiness certification.
     */
    @GetMapping("/report")
    public ResponseEntity<ApiResponse<EnterpriseAcceptanceAssessment>> getReadinessReport() {
        log.info("Generating HUSP enterprise acceptance and production readiness report");
        EnterpriseAcceptanceAssessment assessment = acceptanceService.conductAcceptanceAssessment();
        return ResponseEntity.ok(ApiResponse.success("Enterprise acceptance assessment generated successfully", assessment));
    }

    /**
     * Triggers an on-demand enterprise production-readiness evaluation.
     */
    @PostMapping("/evaluate")
    public ResponseEntity<ApiResponse<EnterpriseAcceptanceAssessment>> evaluateReadiness() {
        log.info("Triggering on-demand HUSP production readiness evaluation");
        EnterpriseAcceptanceAssessment assessment = acceptanceService.conductAcceptanceAssessment();
        return ResponseEntity.ok(ApiResponse.success("Production readiness evaluation completed successfully", assessment));
    }
}

