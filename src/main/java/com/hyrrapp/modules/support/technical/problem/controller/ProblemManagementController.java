package com.hyrrapp.modules.support.technical.problem.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.problem.dto.*;
import com.hyrrapp.modules.support.technical.problem.service.*;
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
@RequestMapping("/api/v1/support/technical/problems")
@RequiredArgsConstructor
public class ProblemManagementController {

    private final ProblemManagementService problemManagementService;
    private final ProblemCorrelationService problemCorrelationService;
    private final RootCauseAnalysisService rootCauseAnalysisService;
    private final WorkaroundService workaroundService;
    private final CorrectiveActionService correctiveActionService;

    // --- Problem CRUD & Lifecycle ---

    @PostMapping
    @PreAuthorize("@supportSecurity.canManageProblems()")
    public ResponseEntity<ProblemResponse> createProblem(
            @Valid @RequestBody CreateProblemRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        ProblemResponse response = problemManagementService.createProblem(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    @PreAuthorize("@supportSecurity.canViewProblems()")
    public ResponseEntity<List<ProblemResponse>> listProblems(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(problemManagementService.listProblems(status, category, severity, search));
    }

    @GetMapping("/stats")
    @PreAuthorize("@supportSecurity.canViewProblems()")
    public ResponseEntity<ProblemStatsResponse> getStats() {
        return ResponseEntity.ok(problemManagementService.getStats());
    }

    @GetMapping("/{problemId}")
    @PreAuthorize("@supportSecurity.canViewProblems()")
    public ResponseEntity<ProblemResponse> getProblemById(@PathVariable Long problemId) {
        return ResponseEntity.ok(problemManagementService.getProblemById(problemId));
    }

    @GetMapping("/ref/{reference}")
    @PreAuthorize("@supportSecurity.canViewProblems()")
    public ResponseEntity<ProblemResponse> getProblemByReference(@PathVariable String reference) {
        return ResponseEntity.ok(problemManagementService.getProblemByReference(reference));
    }

    @PutMapping("/{problemId}")
    @PreAuthorize("@supportSecurity.canManageProblems()")
    public ResponseEntity<ProblemResponse> updateProblem(
            @PathVariable Long problemId,
            @Valid @RequestBody UpdateProblemRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(problemManagementService.updateProblem(problemId, request, principal));
    }

    @PostMapping("/{problemId}/status")
    @PreAuthorize("@supportSecurity.canManageProblems()")
    public ResponseEntity<ProblemResponse> transitionStatus(
            @PathVariable Long problemId,
            @Valid @RequestBody TransitionProblemStatusRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(problemManagementService.transitionStatus(problemId, request, principal));
    }

    @GetMapping("/{problemId}/events")
    @PreAuthorize("@supportSecurity.canViewProblems()")
    public ResponseEntity<List<ProblemEventResponse>> getEvents(@PathVariable Long problemId) {
        return ResponseEntity.ok(problemManagementService.getEvents(problemId));
    }

    @GetMapping("/by-case/{caseId}")
    @PreAuthorize("@supportSecurity.canViewProblems()")
    public ResponseEntity<List<ProblemResponse>> getProblemsForCase(@PathVariable String caseId) {
        return ResponseEntity.ok(problemCorrelationService.getProblemsForCase(caseId));
    }

    // --- Case Correlation ---

    @GetMapping("/{problemId}/cases")
    @PreAuthorize("@supportSecurity.canViewProblems()")
    public ResponseEntity<List<CaseAssociationResponse>> getLinkedCases(@PathVariable Long problemId) {
        return ResponseEntity.ok(problemCorrelationService.getLinkedCases(problemId));
    }

    @PostMapping("/{problemId}/cases")
    @PreAuthorize("@supportSecurity.canManageProblems()")
    public ResponseEntity<CaseAssociationResponse> linkCase(
            @PathVariable Long problemId,
            @Valid @RequestBody LinkCaseRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        CaseAssociationResponse response = problemCorrelationService.linkCase(problemId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @DeleteMapping("/{problemId}/cases/{caseId}")
    @PreAuthorize("@supportSecurity.canManageProblems()")
    public ResponseEntity<Map<String, String>> unlinkCase(
            @PathVariable Long problemId,
            @PathVariable String caseId,
            @AuthenticationPrincipal UserPrincipal principal) {
        problemCorrelationService.unlinkCase(problemId, caseId, principal);
        return ResponseEntity.ok(Map.of("message", "Case unlinked successfully", "caseId", caseId));
    }

    // --- Root Cause Analysis & Hypotheses ---

    @GetMapping("/{problemId}/hypotheses")
    @PreAuthorize("@supportSecurity.canViewProblems()")
    public ResponseEntity<List<HypothesisResponse>> listHypotheses(@PathVariable Long problemId) {
        return ResponseEntity.ok(rootCauseAnalysisService.listHypotheses(problemId));
    }

    @PostMapping("/{problemId}/hypotheses")
    @PreAuthorize("@supportSecurity.canManageRootCauseAnalysis()")
    public ResponseEntity<HypothesisResponse> addHypothesis(
            @PathVariable Long problemId,
            @Valid @RequestBody HypothesisRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        HypothesisResponse response = rootCauseAnalysisService.addHypothesis(problemId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping("/{problemId}/hypotheses/{hypothesisReference}/evaluate")
    @PreAuthorize("@supportSecurity.canManageRootCauseAnalysis()")
    public ResponseEntity<HypothesisResponse> evaluateHypothesis(
            @PathVariable Long problemId,
            @PathVariable String hypothesisReference,
            @Valid @RequestBody EvaluateHypothesisRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(rootCauseAnalysisService.evaluateHypothesis(problemId, hypothesisReference, request, principal));
    }

    @PostMapping("/{problemId}/confirm-root-cause")
    @PreAuthorize("@supportSecurity.canConfirmRootCause()")
    public ResponseEntity<ProblemResponse> confirmRootCause(
            @PathVariable Long problemId,
            @Valid @RequestBody ConfirmRootCauseRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(rootCauseAnalysisService.confirmRootCause(problemId, request, principal));
    }

    @GetMapping("/{problemId}/five-whys")
    @PreAuthorize("@supportSecurity.canViewProblems()")
    public ResponseEntity<List<FiveWhysResponse>> getFiveWhys(@PathVariable Long problemId) {
        return ResponseEntity.ok(rootCauseAnalysisService.getFiveWhys(problemId));
    }

    @PutMapping("/{problemId}/five-whys")
    @PreAuthorize("@supportSecurity.canManageRootCauseAnalysis()")
    public ResponseEntity<List<FiveWhysResponse>> saveFiveWhys(
            @PathVariable Long problemId,
            @Valid @RequestBody FiveWhysRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(rootCauseAnalysisService.saveFiveWhys(problemId, request, principal));
    }

    // --- Workarounds ---

    @GetMapping("/{problemId}/workarounds")
    @PreAuthorize("@supportSecurity.canViewProblems()")
    public ResponseEntity<List<WorkaroundResponse>> listWorkarounds(@PathVariable Long problemId) {
        return ResponseEntity.ok(workaroundService.listWorkarounds(problemId));
    }

    @GetMapping("/{problemId}/workarounds/active")
    @PreAuthorize("@supportSecurity.canViewProblems()")
    public ResponseEntity<List<WorkaroundResponse>> getActiveWorkarounds(@PathVariable Long problemId) {
        return ResponseEntity.ok(workaroundService.getActiveWorkarounds(problemId));
    }

    @PostMapping("/{problemId}/workarounds")
    @PreAuthorize("@supportSecurity.canManageWorkarounds()")
    public ResponseEntity<WorkaroundResponse> proposeWorkaround(
            @PathVariable Long problemId,
            @Valid @RequestBody WorkaroundRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        WorkaroundResponse response = workaroundService.proposeWorkaround(problemId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping("/{problemId}/workarounds/{workaroundReference}/status")
    @PreAuthorize("@supportSecurity.canApproveWorkaround()")
    public ResponseEntity<WorkaroundResponse> updateWorkaroundStatus(
            @PathVariable Long problemId,
            @PathVariable String workaroundReference,
            @Valid @RequestBody UpdateWorkaroundStatusRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(workaroundService.updateWorkaroundStatus(problemId, workaroundReference, request, principal));
    }

    // --- Corrective Actions ---

    @GetMapping("/{problemId}/corrective-actions")
    @PreAuthorize("@supportSecurity.canViewProblems()")
    public ResponseEntity<List<CorrectiveActionResponse>> listActions(@PathVariable Long problemId) {
        return ResponseEntity.ok(correctiveActionService.listActions(problemId));
    }

    @PostMapping("/{problemId}/corrective-actions")
    @PreAuthorize("@supportSecurity.canManageCorrectiveActions()")
    public ResponseEntity<CorrectiveActionResponse> createAction(
            @PathVariable Long problemId,
            @Valid @RequestBody CorrectiveActionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        CorrectiveActionResponse response = correctiveActionService.createAction(problemId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping("/{problemId}/corrective-actions/{actionReference}")
    @PreAuthorize("@supportSecurity.canManageCorrectiveActions()")
    public ResponseEntity<CorrectiveActionResponse> updateAction(
            @PathVariable Long problemId,
            @PathVariable String actionReference,
            @RequestBody UpdateCorrectiveActionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(correctiveActionService.updateAction(problemId, actionReference, request, principal));
    }
}
