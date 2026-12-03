package com.hyrrapp.common.iam.compliance;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static com.hyrrapp.common.iam.compliance.ComplianceGovernanceModels.*;

@RestController
@RequestMapping("/api/v1/iam/compliance")
@RequiredArgsConstructor
public class ComplianceGovernanceController {
    private final ComplianceGovernanceService service;

    @GetMapping("/dashboard")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ComplianceDashboardResponse>> dashboard(
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Compliance governance dashboard retrieved",
                service.dashboard(tenantId, actor)));
    }

    @GetMapping("/policies")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<PolicyResponse>>> listPolicies(
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Compliance policies retrieved",
                service.listPolicies(tenantId, actor)));
    }

    @PostMapping("/policies")
    @PreAuthorize("!hasRole('AUDIT_ADMIN')")
    public ResponseEntity<ApiResponse<PolicyResponse>> createPolicy(
            @Valid @RequestBody CreatePolicyRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Compliance policy created",
                service.createPolicy(request, actor)));
    }

    @PostMapping("/policies/{id}/approve")
    @PreAuthorize("!hasRole('AUDIT_ADMIN')")
    public ResponseEntity<ApiResponse<PolicyResponse>> approvePolicy(
            @PathVariable long id,
            @RequestParam long expectedVersion,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Compliance policy approved",
                service.approvePolicy(id, expectedVersion, actor)));
    }

    @GetMapping("/controls")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<ControlResponse>>> listControls(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) FrameworkCode frameworkCode,
            @RequestParam(required = false) ImplementationState state,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Compliance controls retrieved",
                service.listControls(tenantId, frameworkCode, state, page, size, actor)));
    }

    @PostMapping("/controls")
    @PreAuthorize("!hasRole('AUDIT_ADMIN')")
    public ResponseEntity<ApiResponse<ControlResponse>> createControl(
            @Valid @RequestBody CreateControlRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Compliance control mapped",
                service.createControl(request, actor)));
    }

    @GetMapping("/evidence")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<EvidenceResponse>>> listEvidence(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) Long controlId,
            @RequestParam(required = false) EvidenceStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Compliance evidence retrieved",
                service.listEvidence(tenantId, controlId, status, page, size, actor)));
    }

    @PostMapping("/evidence/collect")
    @PreAuthorize("!hasRole('AUDIT_ADMIN')")
    public ResponseEntity<ApiResponse<EvidenceResponse>> collectAutomatedEvidence(
            @Valid @RequestBody CollectEvidenceRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Automated compliance evidence collected",
                service.collectAutomatedEvidence(request, actor)));
    }

    @PostMapping("/evidence/submit")
    @PreAuthorize("!hasRole('AUDIT_ADMIN')")
    public ResponseEntity<ApiResponse<EvidenceResponse>> submitManualEvidence(
            @Valid @RequestBody SubmitManualEvidenceRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Manual compliance evidence submitted",
                service.submitManualEvidence(request, actor)));
    }

    @PostMapping("/evidence/{id}/validate")
    @PreAuthorize("!hasRole('AUDIT_ADMIN')")
    public ResponseEntity<ApiResponse<EvidenceResponse>> validateEvidence(
            @PathVariable long id,
            @Valid @RequestBody ValidateEvidenceRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Compliance evidence validation recorded",
                service.validateEvidence(id, request, actor)));
    }

    @PostMapping("/evidence/{id}/legal-hold")
    @PreAuthorize("!hasRole('AUDIT_ADMIN')")
    public ResponseEntity<ApiResponse<EvidenceResponse>> updateLegalHold(
            @PathVariable long id,
            @Valid @RequestBody LegalHoldRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Compliance evidence legal hold updated",
                service.updateLegalHold(id, request, actor)));
    }

    @DeleteMapping("/evidence/{id}")
    @PreAuthorize("!hasRole('AUDIT_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteEvidence(
            @PathVariable long id,
            @AuthenticationPrincipal UserPrincipal actor) {
        service.deleteEvidence(id, actor);
        return ResponseEntity.ok(ApiResponse.success("Compliance evidence deleted", null));
    }

    @PostMapping("/assessments")
    @PreAuthorize("!hasRole('AUDIT_ADMIN')")
    public ResponseEntity<ApiResponse<AssessmentResponse>> assessControl(
            @Valid @RequestBody AssessControlRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Control effectiveness assessment recorded",
                service.assessControl(request, actor)));
    }

    @GetMapping("/controls/{id}/export")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<EvidencePackageExportResponse>> exportEvidencePackage(
            @PathVariable long id,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Audit evidence package exported",
                service.exportEvidencePackage(id, actor)));
    }

    @GetMapping("/controls/{id}/history")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<ComplianceHistoryResponse>>> getControlHistory(
            @PathVariable long id,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Compliance control audit history retrieved",
                service.getControlHistory(id, actor)));
    }
}
