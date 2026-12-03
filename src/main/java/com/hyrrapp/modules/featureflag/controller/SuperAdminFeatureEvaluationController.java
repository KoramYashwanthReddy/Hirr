package com.hyrrapp.modules.featureflag.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.featureflag.dto.DiagnosticEvaluationRequest;
import com.hyrrapp.modules.featureflag.dto.FeatureEvaluationResult;
import com.hyrrapp.modules.featureflag.service.FeatureEvaluationEngine;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping({"/api/v1/system-roles/features/evaluation", "/api/system-admin/features/evaluation", "/api/super-admin/features/evaluation"})
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
@RequiredArgsConstructor
public class SuperAdminFeatureEvaluationController {

    private final FeatureEvaluationEngine evaluationEngine;

    @PostMapping("/diagnostics")
    public ResponseEntity<ApiResponse<FeatureEvaluationResult>> evaluateDiagnostic(
            @Valid @RequestBody DiagnosticEvaluationRequest request
    ) {
        FeatureEvaluationResult result = evaluationEngine.evaluateDiagnostic(request);
        return ResponseEntity.ok(ApiResponse.success("Diagnostic evaluation completed successfully", result));
    }
}
