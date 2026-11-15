package com.hyrrapp.modules.support.technical.reproduction.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.reproduction.dto.*;
import com.hyrrapp.modules.support.technical.reproduction.service.BugReproductionService;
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
@RequestMapping("/api/v1/support/technical/reproduction-reports")
@RequiredArgsConstructor
public class BugReproductionController {

    private final BugReproductionService reproductionService;

    @PostMapping
    @PreAuthorize("@supportSecurityEvaluator.canManageReproductionReports()")
    public ResponseEntity<ReproductionReportDto> createReproductionReport(
            @Valid @RequestBody CreateReproductionReportRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        ReproductionReportDto created = reproductionService.createReproductionReport(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/{reportId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewReproductionReports()")
    public ResponseEntity<ReproductionReportDto> getReproductionReportById(@PathVariable String reportId) {
        return ResponseEntity.ok(reproductionService.getReproductionReportById(reportId));
    }

    @GetMapping("/case/{caseId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewReproductionReports()")
    public ResponseEntity<List<ReproductionReportDto>> getReproductionReportsForCase(@PathVariable String caseId) {
        return ResponseEntity.ok(reproductionService.getReproductionReportsForCase(caseId));
    }

    @PutMapping("/{reportId}")
    @PreAuthorize("@supportSecurityEvaluator.canManageReproductionReports()")
    public ResponseEntity<ReproductionReportDto> updateReproductionReport(
            @PathVariable String reportId,
            @RequestBody UpdateReproductionReportRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(reproductionService.updateReproductionReport(reportId, request, principal));
    }

    @PostMapping("/{reportId}/steps")
    @PreAuthorize("@supportSecurityEvaluator.canManageReproductionReports()")
    public ResponseEntity<ReproductionStepDto> addReproductionStep(
            @PathVariable String reportId,
            @Valid @RequestBody CreateReproductionStepRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        ReproductionStepDto step = reproductionService.addReproductionStep(reportId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(step);
    }

    @PostMapping("/{reportId}/attempts")
    @PreAuthorize("@supportSecurityEvaluator.canManageReproductionReports()")
    public ResponseEntity<ReproductionAttemptDto> recordReproductionAttempt(
            @PathVariable String reportId,
            @Valid @RequestBody RecordReproductionAttemptRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        ReproductionAttemptDto attempt = reproductionService.recordReproductionAttempt(reportId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(attempt);
    }

    @PostMapping("/{reportId}/evaluate")
    @PreAuthorize("@supportSecurityEvaluator.canManageReproductionReports()")
    public ResponseEntity<ReproductionReportDto> evaluateOutcome(
            @PathVariable String reportId,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal principal) {
        String outcome = body.get("outcome");
        String verificationNotes = body.get("verificationNotes");
        return ResponseEntity.ok(reproductionService.evaluateOutcome(reportId, outcome, verificationNotes, principal));
    }
}
