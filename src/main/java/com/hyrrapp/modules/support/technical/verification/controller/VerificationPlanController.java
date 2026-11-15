package com.hyrrapp.modules.support.technical.verification.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.verification.dto.*;
import com.hyrrapp.modules.support.technical.verification.service.VerificationExecutionService;
import com.hyrrapp.modules.support.technical.verification.service.VerificationPlanService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/technical/verification-plans")
@RequiredArgsConstructor
public class VerificationPlanController {

    private final VerificationPlanService planService;
    private final VerificationExecutionService executionService;

    @PostMapping("/resolution/{resolutionId}")
    @PreAuthorize("@supportSecurity.canCreateVerificationPlans()")
    public ResponseEntity<VerificationPlanResponse> createPlan(
            @PathVariable Long resolutionId,
            @Valid @RequestBody CreateVerificationPlanRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        VerificationPlanResponse response = planService.createPlan(resolutionId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    @PreAuthorize("@supportSecurity.canViewResolutions()")
    public ResponseEntity<VerificationPlanResponse> getPlanById(
            @PathVariable Long id) {
        return ResponseEntity.ok(planService.getPlanById(id));
    }

    @GetMapping("/resolution/{resolutionId}/active")
    @PreAuthorize("@supportSecurity.canViewResolutions()")
    public ResponseEntity<VerificationPlanResponse> getActivePlanForResolution(
            @PathVariable Long resolutionId) {
        VerificationPlanResponse plan = planService.getActivePlanForResolution(resolutionId);
        if (plan == null) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok(plan);
    }

    @PostMapping("/{id}/status")
    @PreAuthorize("@supportSecurity.canCreateVerificationPlans()")
    public ResponseEntity<VerificationPlanResponse> updatePlanStatus(
            @PathVariable Long id,
            @RequestParam String status,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(planService.updatePlanStatus(id, status, principal));
    }

    @PostMapping("/{id}/criteria")
    @PreAuthorize("@supportSecurity.canCreateVerificationPlans()")
    public ResponseEntity<VerificationCriterionResponse> addCriterion(
            @PathVariable Long id,
            @Valid @RequestBody CreateVerificationCriterionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        VerificationCriterionResponse response = planService.addCriterion(id, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping("/{id}/criteria/{criterionReference}")
    @PreAuthorize("@supportSecurity.canCreateVerificationPlans()")
    public ResponseEntity<VerificationCriterionResponse> updateCriterion(
            @PathVariable Long id,
            @PathVariable String criterionReference,
            @Valid @RequestBody UpdateVerificationCriterionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(planService.updateCriterion(id, criterionReference, request, principal));
    }

    @GetMapping("/{id}/criteria")
    @PreAuthorize("@supportSecurity.canViewResolutions()")
    public ResponseEntity<List<VerificationCriterionResponse>> getCriteria(
            @PathVariable Long id) {
        return ResponseEntity.ok(planService.getCriteria(id));
    }

    @PostMapping("/{id}/criteria/{criterionReference}/executions")
    @PreAuthorize("@supportSecurity.canExecuteVerificationCriteria()")
    public ResponseEntity<VerificationExecutionResponse> recordExecution(
            @PathVariable Long id,
            @PathVariable String criterionReference,
            @Valid @RequestBody RecordVerificationExecutionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        VerificationExecutionResponse response = executionService.recordExecution(id, criterionReference, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}/criteria/{criterionReference}/executions")
    @PreAuthorize("@supportSecurity.canViewResolutions()")
    public ResponseEntity<List<VerificationExecutionResponse>> getExecutionsForCriterion(
            @PathVariable Long id,
            @PathVariable String criterionReference) {
        return ResponseEntity.ok(executionService.getExecutionsForCriterion(id, criterionReference));
    }

    @GetMapping("/{id}/executions")
    @PreAuthorize("@supportSecurity.canViewResolutions()")
    public ResponseEntity<List<VerificationExecutionResponse>> getExecutionsForPlan(
            @PathVariable Long id) {
        return ResponseEntity.ok(executionService.getExecutionsForPlan(id));
    }
}

