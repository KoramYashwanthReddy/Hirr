package com.hyrrapp.modules.support.incident.impact.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.incident.impact.dto.*;
import com.hyrrapp.modules.support.incident.impact.service.CustomerImpactAssessmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/major-incidents/{incidentId}/impact-assessments")
@RequiredArgsConstructor
public class IncidentImpactAssessmentController {

    private final CustomerImpactAssessmentService assessmentService;

    @PostMapping
    public ResponseEntity<ImpactAssessmentResponse> createAssessment(
            @PathVariable Long incidentId,
            @Valid @RequestBody CreateImpactAssessmentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        ImpactAssessmentResponse response = assessmentService.createAssessment(incidentId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<ImpactAssessmentResponse> getAssessment(
            @PathVariable Long incidentId,
            @AuthenticationPrincipal UserPrincipal principal) {
        ImpactAssessmentResponse response = assessmentService.getAssessmentByIncidentId(incidentId, principal);
        return ResponseEntity.ok(response);
    }

    @PutMapping
    public ResponseEntity<ImpactAssessmentResponse> updateAssessment(
            @PathVariable Long incidentId,
            @Valid @RequestBody UpdateImpactAssessmentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        ImpactAssessmentResponse response = assessmentService.updateAssessment(incidentId, request, principal);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/dimensions")
    public ResponseEntity<ImpactDimensionResponse> addDimension(
            @PathVariable Long incidentId,
            @Valid @RequestBody AddImpactDimensionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        ImpactDimensionResponse response = assessmentService.addDimension(incidentId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @DeleteMapping("/dimensions/{dimensionId}")
    public ResponseEntity<Void> removeDimension(
            @PathVariable Long incidentId,
            @PathVariable Long dimensionId,
            @AuthenticationPrincipal UserPrincipal principal) {
        assessmentService.removeDimension(incidentId, dimensionId, principal);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/companies")
    public ResponseEntity<AffectedCompanyResponse> associateCompany(
            @PathVariable Long incidentId,
            @Valid @RequestBody AssociateAffectedCompanyRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        AffectedCompanyResponse response = assessmentService.associateCompany(incidentId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @DeleteMapping("/companies/{companyAssociationId}")
    public ResponseEntity<Void> removeCompany(
            @PathVariable Long incidentId,
            @PathVariable Long companyAssociationId,
            @Valid @RequestBody RemoveAffectedCompanyRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        assessmentService.removeCompany(incidentId, companyAssociationId, request, principal);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/evidence")
    public ResponseEntity<ImpactEvidenceResponse> attachEvidence(
            @PathVariable Long incidentId,
            @Valid @RequestBody AttachImpactEvidenceRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        ImpactEvidenceResponse response = assessmentService.attachEvidence(incidentId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/verify")
    public ResponseEntity<ImpactAssessmentResponse> verifyAssessment(
            @PathVariable Long incidentId,
            @Valid @RequestBody VerifyImpactAssessmentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        ImpactAssessmentResponse response = assessmentService.verifyAssessment(incidentId, request, principal);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/reopen")
    public ResponseEntity<ImpactAssessmentResponse> reopenAssessment(
            @PathVariable Long incidentId,
            @Valid @RequestBody ReopenImpactAssessmentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        ImpactAssessmentResponse response = assessmentService.reopenAssessment(incidentId, request, principal);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/history")
    public ResponseEntity<List<AssessmentHistoryResponse>> getAssessmentHistory(
            @PathVariable Long incidentId,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<AssessmentHistoryResponse> history = assessmentService.getAssessmentHistory(incidentId, principal);
        return ResponseEntity.ok(history);
    }
}

