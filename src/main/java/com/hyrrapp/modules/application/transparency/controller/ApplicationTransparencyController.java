package com.hyrrapp.modules.application.transparency.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.application.transparency.dto.ApplicationDeadlineDto;
import com.hyrrapp.modules.application.transparency.dto.ApplicationNextStepDto;
import com.hyrrapp.modules.application.transparency.dto.ApplicationTransparencySummaryDto;
import com.hyrrapp.modules.application.transparency.dto.CandidateTimelineEventDto;
import com.hyrrapp.modules.application.transparency.dto.ResponseCommitmentDto;
import com.hyrrapp.modules.application.transparency.service.ApplicationTransparencyService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Slf4j
@RequestMapping({"/api/applications", "/api/v1/applications"})
@RequiredArgsConstructor
public class ApplicationTransparencyController {

    private final ApplicationTransparencyService transparencyService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.featureflag.service.FeatureEvaluationEngine> featureEvaluationEngineProvider;

    private boolean isFeatureEnabled(String flagKey, UserPrincipal principal) {
        if (featureEvaluationEngineProvider == null) return true;
        var engine = featureEvaluationEngineProvider.getIfAvailable();
        if (engine == null) return true;
        try {
            if (principal != null) {
                var ctx = com.hyrrapp.modules.featureflag.dto.FeatureEvaluationContext.builder()
                        .userId(principal.getId())
                        .role(principal.getRole() != null ? principal.getRole().name() : null)
                        .build();
                return engine.isEnabled(flagKey, ctx);
            }
            return engine.isEnabled(flagKey);
        } catch (Exception ex) {
            return true;
        }
    }

    @GetMapping("/{applicationId}/transparency")
    public ResponseEntity<ApiResponse<ApplicationTransparencySummaryDto>> getApplicationTransparency(
            @PathVariable Long applicationId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        if (!isFeatureEnabled(com.hyrrapp.modules.jobs.features.TrustedJobSearchFeatureFlags.FLAG_RESPONSE_COMMITMENTS, userPrincipal)) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE)
                    .body(ApiResponse.error("Application response transparency is currently disabled"));
        }

        String email = userPrincipal != null ? userPrincipal.getUsername() : null;
        ApplicationTransparencySummaryDto summary = transparencyService.getApplicationTransparency(applicationId, email);
        return ResponseEntity.ok(ApiResponse.success("Application transparency details retrieved successfully", summary));
    }

    @GetMapping("/{applicationId}/timeline")
    public ResponseEntity<ApiResponse<List<CandidateTimelineEventDto>>> getApplicationTimeline(
            @PathVariable Long applicationId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        if (!isFeatureEnabled(com.hyrrapp.modules.jobs.features.TrustedJobSearchFeatureFlags.FLAG_RESPONSE_COMMITMENTS, userPrincipal)) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE)
                    .body(ApiResponse.error("Application response transparency is currently disabled"));
        }

        String email = userPrincipal != null ? userPrincipal.getUsername() : null;
        List<CandidateTimelineEventDto> timeline = transparencyService.getCandidateTimeline(applicationId, email, page, size);
        return ResponseEntity.ok(ApiResponse.success("Application timeline retrieved successfully", timeline));
    }

    @GetMapping("/{applicationId}/commitments")
    public ResponseEntity<ApiResponse<List<ResponseCommitmentDto>>> getApplicationCommitments(
            @PathVariable Long applicationId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        if (!isFeatureEnabled(com.hyrrapp.modules.jobs.features.TrustedJobSearchFeatureFlags.FLAG_RESPONSE_COMMITMENTS, userPrincipal)) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE)
                    .body(ApiResponse.error("Application response transparency is currently disabled"));
        }

        String email = userPrincipal != null ? userPrincipal.getUsername() : null;
        List<ResponseCommitmentDto> commitments = transparencyService.getCommitmentsForApplication(applicationId, email);
        return ResponseEntity.ok(ApiResponse.success("Response commitments retrieved successfully", commitments));
    }

    @GetMapping("/{applicationId}/next-steps")
    public ResponseEntity<ApiResponse<List<ApplicationNextStepDto>>> getApplicationNextSteps(
            @PathVariable Long applicationId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String email = userPrincipal != null ? userPrincipal.getUsername() : null;
        List<ApplicationNextStepDto> nextSteps = transparencyService.getNextSteps(applicationId, email);
        return ResponseEntity.ok(ApiResponse.success("Application next steps retrieved successfully", nextSteps));
    }

    @GetMapping("/{applicationId}/deadlines")
    public ResponseEntity<ApiResponse<List<ApplicationDeadlineDto>>> getApplicationDeadlines(
            @PathVariable Long applicationId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        if (!isFeatureEnabled(com.hyrrapp.modules.jobs.features.TrustedJobSearchFeatureFlags.FLAG_RESPONSE_COMMITMENTS, userPrincipal)) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE)
                    .body(ApiResponse.error("Application response transparency is currently disabled"));
        }

        String email = userPrincipal != null ? userPrincipal.getUsername() : null;
        List<ApplicationDeadlineDto> deadlines = transparencyService.getDeadlines(applicationId, email);
        return ResponseEntity.ok(ApiResponse.success("Application deadlines retrieved successfully", deadlines));
    }
}
