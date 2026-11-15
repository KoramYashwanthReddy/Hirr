package com.hyrrapp.modules.support.technical.problem.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.problem.dto.*;
import com.hyrrapp.modules.support.technical.problem.service.RecurringIssueDetectionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/technical/problem-detections")
@RequiredArgsConstructor
public class RecurringIssueDetectionController {

    private final RecurringIssueDetectionService detectionService;

    @GetMapping
    @PreAuthorize("@supportSecurity.canReviewProblemDetections()")
    public ResponseEntity<List<DetectionCandidateResponse>> listCandidates(
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok(detectionService.listCandidates(status));
    }

    @PostMapping("/evaluate")
    @PreAuthorize("@supportSecurity.canManageProblemDetections()")
    public ResponseEntity<Map<String, Object>> evaluateObservations() {
        int processed = detectionService.evaluateObservations();
        return ResponseEntity.ok(Map.of(
                "message", "Diagnostic error observations evaluated for recurring patterns",
                "processedObservations", processed
        ));
    }

    @PutMapping("/{candidateId}/review")
    @PreAuthorize("@supportSecurity.canManageProblemDetections()")
    public ResponseEntity<DetectionCandidateResponse> reviewCandidate(
            @PathVariable Long candidateId,
            @Valid @RequestBody ReviewDetectionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(detectionService.reviewCandidate(candidateId, request, principal));
    }

    @PostMapping("/{candidateId}/convert")
    @PreAuthorize("@supportSecurity.canManageProblemDetections()")
    public ResponseEntity<ProblemResponse> convertCandidateToProblem(
            @PathVariable Long candidateId,
            @Valid @RequestBody ConvertDetectionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        ProblemResponse response = detectionService.convertCandidateToProblem(candidateId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
