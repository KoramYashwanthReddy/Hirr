package com.hyrrapp.governance.controller;

import com.hyrrapp.governance.dto.FeatureEvaluationRequest;
import com.hyrrapp.governance.dto.FeatureEvaluationResponse;
import com.hyrrapp.governance.service.FeatureFlagService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/features/evaluate")
@RequiredArgsConstructor
public class FeatureEvaluationController {

    private final FeatureFlagService featureFlagService;

    @PostMapping
    public ResponseEntity<FeatureEvaluationResponse> evaluateFeature(@Valid @RequestBody FeatureEvaluationRequest request) {
        return ResponseEntity.ok(featureFlagService.evaluateFeature(request));
    }

    @GetMapping("/{flagKey}")
    public ResponseEntity<FeatureEvaluationResponse> evaluateSimple(
            @PathVariable String flagKey,
            @RequestParam(required = false) String userId,
            @RequestParam(required = false) String tenantId
    ) {
        FeatureEvaluationRequest request = FeatureEvaluationRequest.builder()
                .flagKey(flagKey)
                .userId(userId)
                .tenantId(tenantId)
                .build();
        return ResponseEntity.ok(featureFlagService.evaluateFeature(request));
    }
}
