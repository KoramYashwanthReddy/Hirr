package com.hyrrapp.common.iam.explorer;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static com.hyrrapp.common.iam.explorer.IamExplorerModels.*;

@RestController
@RequestMapping("/api/v1/iam/explorer")
@RequiredArgsConstructor
public class IamExplorerController {

    private final IamIdentityExplorerService identityService;
    private final IamEffectiveAccessService effectiveAccessService;
    private final IamAccessAssignmentGovernanceService assignmentService;

    @GetMapping("/identities")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<IdentitySummary>>> listIdentities(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) IdentityClassification classification,
            @RequestParam(required = false) Boolean activeOnly,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Identity directory retrieved",
                identityService.listIdentities(tenantId, search, classification, activeOnly, page, size, actor)
        ));
    }

    @GetMapping("/identities/{principalId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<IdentityAccessDetail>> getIdentityDetail(
            @PathVariable long principalId,
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Identity access detail retrieved",
                identityService.getIdentityDetail(principalId, tenantId, actor)
        ));
    }

    @GetMapping("/identities/compare")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<IdentityComparisonResponse>> compareIdentities(
            @RequestParam long leftPrincipalId,
            @RequestParam long rightPrincipalId,
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Identity comparison retrieved",
                identityService.compareIdentities(leftPrincipalId, rightPrincipalId, tenantId, actor)
        ));
    }

    @GetMapping("/identities/{principalId}/effective-access")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<EffectiveAccessAnalysisResponse>> analyzeEffectiveAccess(
            @PathVariable long principalId,
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Effective access analysis retrieved",
                effectiveAccessService.analyzeEffectiveAccess(principalId, tenantId, actor)
        ));
    }

    @PostMapping("/effective-access/simulate")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<AccessSimulationResponse>> simulateAccess(
            @Valid @RequestBody AccessSimulationRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Effective access simulation completed",
                effectiveAccessService.simulateAccess(request, actor)
        ));
    }

    @GetMapping("/identities/{principalId}/effective-access/export")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<String> exportEffectiveAccess(
            @PathVariable long principalId,
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        String csv = effectiveAccessService.exportEffectiveAccessCsv(principalId, tenantId, actor);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=effective-access-" + principalId + ".csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csv);
    }

    @PostMapping("/assignments/impact-preview")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<AssignmentImpactPreview>> previewAssignmentImpact(
            @Valid @RequestBody CreateAssignmentRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Assignment impact preview computed",
                assignmentService.previewImpact(request, actor)
        ));
    }

    @GetMapping("/assignments/requests")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<AssignmentRequestResponse>>> listAssignmentRequests(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) Long principalId,
            @RequestParam(required = false) AssignmentRequestStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Assignment governance requests retrieved",
                assignmentService.listRequests(tenantId, principalId, status, page, size, actor)
        ));
    }

    @PostMapping("/assignments/requests")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN') and !hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<AssignmentRequestResponse>> submitAssignmentRequest(
            @Valid @RequestBody CreateAssignmentRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Access assignment governance request submitted",
                assignmentService.submitAssignmentRequest(request, actor)
        ));
    }

    @PostMapping("/assignments/requests/bulk")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN') and !hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<List<AssignmentRequestResponse>>> submitBulkAssignmentRequests(
            @Valid @RequestBody BulkAssignmentRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Bulk access assignment governance requests submitted",
                assignmentService.submitBulkAssignmentRequests(request, actor)
        ));
    }

    @PostMapping("/assignments/requests/{requestId}/decision")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN') and !hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<AssignmentRequestResponse>> decideAssignmentRequest(
            @PathVariable long requestId,
            @Valid @RequestBody AssignmentDecisionRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Assignment governance decision recorded",
                assignmentService.decideRequest(requestId, request, actor)
        ));
    }

    @PostMapping("/assignments/requests/{requestId}/execute")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN') and !hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<AssignmentRequestResponse>> executeAssignmentRequest(
            @PathVariable long requestId,
            @Valid @RequestBody AssignmentExecuteRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Assignment provisioning attempt processed",
                assignmentService.executeRequest(requestId, request, actor)
        ));
    }
}
