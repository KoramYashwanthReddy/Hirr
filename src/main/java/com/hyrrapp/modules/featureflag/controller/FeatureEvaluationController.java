package com.hyrrapp.modules.featureflag.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.featureflag.dto.FeatureEvaluationResult;
import com.hyrrapp.modules.featureflag.service.FeatureEvaluationEngine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/features")
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
public class FeatureEvaluationController {

    private final FeatureEvaluationEngine evaluationEngine;

    @GetMapping("/evaluate/{featureKey}")
    public ResponseEntity<ApiResponse<FeatureEvaluationResult>> evaluateFeature(
            @PathVariable String featureKey
    ) {
        // Evaluates strictly using server-side SecurityContext (no untrusted client overrides)
        FeatureEvaluationResult result = evaluationEngine.evaluate(featureKey, null);
        return ResponseEntity.ok(ApiResponse.success("Feature evaluated successfully", result));
    }
}
