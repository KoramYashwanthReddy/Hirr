package com.hyrrapp.common.iam.governance;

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

import static com.hyrrapp.common.iam.governance.IamGovernanceModels.*;

@RestController
@RequestMapping("/api/v1/iam/governance")
@RequiredArgsConstructor
public class IamGovernanceController {

    private final IamGovernanceHubService hubService;
    private final IamPolicyGovernanceService policyService;

    @GetMapping("/dashboard")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<GovernanceHubDashboard>> dashboard(
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Enterprise IAM governance hub dashboard retrieved",
                hubService.getDashboard(tenantId, actor)
        ));
    }

    @GetMapping("/inbox")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<UnifiedApprovalItem>>> unifiedInbox(
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Unified governance approval inbox retrieved",
                hubService.listUnifiedInbox(tenantId, actor)
        ));
    }

    @PostMapping("/inbox/bulk-decision")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN') and !hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<BulkApprovalResult>> bulkDecide(
            @Valid @RequestBody BulkApprovalRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Bulk governance decision processed",
                hubService.bulkDecide(request, actor)
        ));
    }

    @GetMapping("/policies")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<PolicyVersionSummary>>> listPolicies(
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Policy versions retrieved",
                policyService.listPolicyVersions(tenantId, actor)
        ));
    }

    @GetMapping("/policies/compare")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PolicyVersionComparison>> comparePolicyVersions(
            @RequestParam String policyKey,
            @RequestParam String baseVersion,
            @RequestParam String targetVersion,
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Policy version comparison retrieved",
                policyService.compareVersions(policyKey, baseVersion, targetVersion, tenantId, actor)
        ));
    }

    @PostMapping("/policies/simulate")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PolicySimulationResponse>> simulatePolicy(
            @Valid @RequestBody PolicySimulationRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Isolated policy simulation completed",
                policyService.simulatePolicy(request, actor)
        ));
    }

    @GetMapping("/policies/requests")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<PolicyChangeRequestResponse>>> listPolicyRequests(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) PolicyRequestStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Policy governance requests retrieved",
                policyService.listPolicyRequests(tenantId, status, page, size, actor)
        ));
    }

    @PostMapping("/policies/requests")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN') and !hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<PolicyChangeRequestResponse>> submitPolicyRequest(
            @Valid @RequestBody CreatePolicyChangeRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Policy governance request submitted",
                policyService.submitPolicyRequest(request, actor)
        ));
    }

    @PostMapping("/policies/requests/{requestId}/decision")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN') and !hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<PolicyChangeRequestResponse>> decidePolicyRequest(
            @PathVariable long requestId,
            @Valid @RequestBody PolicyDecisionRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Policy governance decision recorded",
                policyService.decidePolicyRequest(requestId, request, actor)
        ));
    }

    @PostMapping("/policies/requests/{requestId}/publish")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN') and !hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<PolicyChangeRequestResponse>> publishPolicyRequest(
            @PathVariable long requestId,
            @Valid @RequestBody PolicyPublishRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Policy publication processed",
                policyService.publishPolicyRequest(requestId, request, actor)
        ));
    }
}
