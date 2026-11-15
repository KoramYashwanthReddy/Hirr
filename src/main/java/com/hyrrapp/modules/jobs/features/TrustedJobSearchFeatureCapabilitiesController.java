package com.hyrrapp.modules.jobs.features;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.featureflag.service.FeatureEvaluationEngine;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public REST endpoint exposing client capability flags for Trusted Job Search.
 * Ensures the candidate frontend reflects authoritative backend release states
 * without exposing internal rollout rules or security boundaries.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/jobs/features", "/api/jobs/features"})
public class TrustedJobSearchFeatureCapabilitiesController {

    private final ObjectProvider<FeatureEvaluationEngine> evaluationEngineProvider;

    @Autowired
    public TrustedJobSearchFeatureCapabilitiesController(ObjectProvider<FeatureEvaluationEngine> evaluationEngineProvider) {
        this.evaluationEngineProvider = evaluationEngineProvider;
    }

    @GetMapping("/capabilities")
    public ResponseEntity<ApiResponse<TrustedJobSearchCapabilitiesDto>> getPublicCapabilities() {
        FeatureEvaluationEngine engine = evaluationEngineProvider.getIfAvailable();

        boolean verification = true;
        boolean matching = true;
        boolean commitments = true;
        boolean filters = true;

        if (engine != null) {
            try {
                verification = engine.isEnabled(TrustedJobSearchFeatureFlags.FLAG_VERIFICATION_BADGE);
                matching = engine.isEnabled(TrustedJobSearchFeatureFlags.FLAG_EXPLAINABLE_MATCH);
                commitments = engine.isEnabled(TrustedJobSearchFeatureFlags.FLAG_RESPONSE_COMMITMENTS);
                filters = engine.isEnabled(TrustedJobSearchFeatureFlags.FLAG_ENHANCED_FILTERS);
            } catch (Exception ex) {
                log.warn("[FEATURE_ALERT] Error resolving public capabilities: {}. Defaulting safely.", ex.getMessage());
            }
        }

        TrustedJobSearchCapabilitiesDto capabilities = TrustedJobSearchCapabilitiesDto.builder()
                .verificationBadges(verification)
                .explainableMatch(matching)
                .responseCommitments(commitments)
                .enhancedFilters(filters)
                .build();

        return ResponseEntity.ok(ApiResponse.success("Public feature capabilities resolved", capabilities));
    }
}

