package com.hyrrapp.search.handover;

import com.hyrrapp.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Administrative controller for HUSP final project handover, 60-module matrix review,
 * and operational sign-off (Module 60).
 * Restricted strictly to platform administrators (ROLE_ADMIN, ROLE_SUPERADMIN, ROLE_SUPER_ADMIN).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/admin/handover")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN')")
public class ProjectHandoverAdminController {

    private final ProjectHandoverService handoverService;

    /**
     * Retrieves the definitive final project handover assessment.
     */
    @GetMapping("/assessment")
    public ResponseEntity<ApiResponse<FinalProjectHandoverAssessment>> getHandoverAssessment() {
        log.info("Generating HUSP final project handover assessment");
        FinalProjectHandoverAssessment assessment = handoverService.generateFinalHandoverAssessment();
        return ResponseEntity.ok(ApiResponse.success("Final project handover assessment generated successfully", assessment));
    }

    /**
     * Retrieves the canonical 60-module completion matrix.
     */
    @GetMapping("/matrix")
    public ResponseEntity<ApiResponse<List<ModuleCompletionSummary>>> getCanonicalModuleMatrix() {
        log.info("Retrieving HUSP canonical 60-module matrix");
        List<ModuleCompletionSummary> matrix = handoverService.buildCanonical60ModuleMatrix();
        return ResponseEntity.ok(ApiResponse.success("Canonical 60-module matrix retrieved successfully", matrix));
    }

    /**
     * Executes the formal project handover sign-off.
     */
    @PostMapping("/sign-off")
    public ResponseEntity<ApiResponse<FinalProjectHandoverAssessment>> executeHandoverSignOff() {
        log.info("Executing HUSP formal project handover sign-off");
        FinalProjectHandoverAssessment assessment = handoverService.generateFinalHandoverAssessment();
        return ResponseEntity.ok(ApiResponse.success("HUSP project handover sign-off executed successfully", assessment));
    }
}

