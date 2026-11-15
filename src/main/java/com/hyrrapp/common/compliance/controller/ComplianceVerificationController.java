package com.hyrrapp.common.compliance.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.compliance.dto.*;
import com.hyrrapp.common.compliance.service.ComplianceVerificationService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/compliance")
@RequiredArgsConstructor
public class ComplianceVerificationController {

    private final ComplianceVerificationService complianceService;

    @GetMapping("/catalog")
    @PreAuthorize("@supportSecurityEvaluator.canViewComplianceDashboard()")
    public ResponseEntity<ApiResponse<ComplianceCatalogDto>> getCatalog() {
        ComplianceCatalogDto catalog = complianceService.getCatalog();
        return ResponseEntity.ok(ApiResponse.success("Compliance verification catalog retrieved successfully", catalog));
    }

    @GetMapping("/summary")
    @PreAuthorize("@supportSecurityEvaluator.canViewComplianceDashboard()")
    public ResponseEntity<ApiResponse<ComplianceSummaryDto>> getSummary() {
        ComplianceSummaryDto summary = complianceService.getSummary();
        return ResponseEntity.ok(ApiResponse.success("Compliance summary metrics retrieved successfully", summary));
    }

    @GetMapping("/frameworks")
    @PreAuthorize("@supportSecurityEvaluator.canViewComplianceDashboard()")
    public ResponseEntity<ApiResponse<List<ComplianceFrameworkDto>>> getFrameworks(
            @RequestParam(required = false) Boolean applicableOnly) {
        List<ComplianceFrameworkDto> frameworks = complianceService.getFrameworks(applicableOnly);
        return ResponseEntity.ok(ApiResponse.success("Compliance frameworks retrieved successfully", frameworks));
    }

    @GetMapping("/requirements")
    @PreAuthorize("@supportSecurityEvaluator.canViewComplianceDashboard()")
    public ResponseEntity<ApiResponse<List<ComplianceRequirementDto>>> getRequirements(
            @RequestParam(required = false) String frameworkId) {
        List<ComplianceRequirementDto> requirements = complianceService.getRequirements(frameworkId);
        return ResponseEntity.ok(ApiResponse.success("Compliance requirements retrieved successfully", requirements));
    }

    @GetMapping("/controls")
    @PreAuthorize("@supportSecurityEvaluator.canViewComplianceDashboard()")
    public ResponseEntity<ApiResponse<List<ComplianceControlDto>>> getControls() {
        List<ComplianceControlDto> controls = complianceService.getControls();
        return ResponseEntity.ok(ApiResponse.success("Compliance controls retrieved successfully", controls));
    }

    @GetMapping("/control-mappings")
    @PreAuthorize("@supportSecurityEvaluator.canViewComplianceDashboard()")
    public ResponseEntity<ApiResponse<List<ComplianceControlMappingDto>>> getControlMappings() {
        List<ComplianceControlMappingDto> mappings = complianceService.getControlMappings();
        return ResponseEntity.ok(ApiResponse.success("Control-to-requirement mappings retrieved successfully", mappings));
    }

    @PostMapping("/assessments/run")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteComplianceAssessment()")
    public ResponseEntity<ApiResponse<ComplianceAssessmentDto>> runAssessment(
            @RequestBody(required = false) RunAssessmentRequest request,
            @AuthenticationPrincipal UserPrincipal actor,
            HttpServletRequest httpServletRequest) {
        String ip = httpServletRequest != null ? httpServletRequest.getRemoteAddr() : "127.0.0.1";
        ComplianceAssessmentDto assessment = complianceService.runAssessment(request, actor, ip);
        return ResponseEntity.ok(ApiResponse.success("Compliance verification assessment executed successfully", assessment));
    }

    @GetMapping("/assessments")
    @PreAuthorize("@supportSecurityEvaluator.canViewComplianceDashboard()")
    public ResponseEntity<ApiResponse<List<ComplianceAssessmentDto>>> getAssessments() {
        List<ComplianceAssessmentDto> assessments = complianceService.getAssessments();
        return ResponseEntity.ok(ApiResponse.success("Compliance assessments retrieved successfully", assessments));
    }

    @GetMapping("/assessments/{assessmentId}/results")
    @PreAuthorize("@supportSecurityEvaluator.canViewComplianceDashboard()")
    public ResponseEntity<ApiResponse<List<ComplianceVerificationResultDto>>> getVerificationResults(
            @PathVariable String assessmentId) {
        List<ComplianceVerificationResultDto> results = complianceService.getVerificationResults(assessmentId);
        return ResponseEntity.ok(ApiResponse.success("Verification results retrieved successfully", results));
    }

    @GetMapping("/evidence")
    @PreAuthorize("@supportSecurityEvaluator.canViewComplianceDashboard()")
    public ResponseEntity<ApiResponse<List<ComplianceEvidenceDto>>> getEvidence(
            @RequestParam(required = false) String controlId) {
        List<ComplianceEvidenceDto> evidence = complianceService.getEvidenceList(controlId);
        return ResponseEntity.ok(ApiResponse.success("Compliance evidence retrieved successfully", evidence));
    }

    @GetMapping("/gaps")
    @PreAuthorize("@supportSecurityEvaluator.canViewComplianceDashboard()")
    public ResponseEntity<ApiResponse<List<ComplianceGapDto>>> getGaps(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String severity) {
        List<ComplianceGapDto> gaps = complianceService.getComplianceGaps(status, severity);
        return ResponseEntity.ok(ApiResponse.success("Compliance gaps retrieved successfully", gaps));
    }

    @GetMapping("/exceptions")
    @PreAuthorize("@supportSecurityEvaluator.canViewComplianceDashboard()")
    public ResponseEntity<ApiResponse<List<ComplianceExceptionDto>>> getExceptions(
            @RequestParam(required = false) Boolean activeOnly) {
        List<ComplianceExceptionDto> exceptions = complianceService.getComplianceExceptions(activeOnly);
        return ResponseEntity.ok(ApiResponse.success("Compliance exceptions retrieved successfully", exceptions));
    }

    @PostMapping("/exceptions")
    @PreAuthorize("@supportSecurityEvaluator.canManageComplianceExceptions()")
    public ResponseEntity<ApiResponse<ComplianceExceptionDto>> createException(
            @Valid @RequestBody CreateComplianceExceptionRequest request,
            @AuthenticationPrincipal UserPrincipal actor,
            HttpServletRequest httpServletRequest) {
        String ip = httpServletRequest != null ? httpServletRequest.getRemoteAddr() : "127.0.0.1";
        ComplianceExceptionDto exception = complianceService.createComplianceException(request, actor, ip);
        return ResponseEntity.ok(ApiResponse.success("Compliance exception approved and registered successfully", exception));
    }

    @GetMapping("/report")
    @PreAuthorize("@supportSecurityEvaluator.canViewComplianceDashboard()")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getReport(
            @RequestParam(required = false) String frameworkId,
            @RequestParam(required = false, defaultValue = "JSON") String format) {
        Map<String, Object> report = complianceService.generateComplianceReport(frameworkId, format);
        return ResponseEntity.ok(ApiResponse.success("Compliance report generated successfully", report));
    }
}

