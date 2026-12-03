package com.hyrrapp.common.iam.certification;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

import static com.hyrrapp.common.iam.certification.CertificationModels.*;

@RestController
@RequestMapping("/api/v1/iam/certification")
@RequiredArgsConstructor
public class AccessCertificationController {
    private final AccessCertificationService service;

    @GetMapping("/dashboard")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CertificationDashboardResponse>> dashboard(
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Certification dashboard retrieved", service.dashboard(tenantId, actor)));
    }

    @GetMapping("/campaigns")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<CampaignResponse>>> listCampaigns(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) CampaignStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Certification campaigns retrieved",
                service.listCampaigns(tenantId, status, page, size, actor)));
    }

    @PostMapping("/campaigns")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<CampaignResponse>> createCampaign(
            @Valid @RequestBody CreateCampaignRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Certification campaign created", service.createCampaign(request, actor)));
    }

    @PostMapping("/campaigns/{id}/launch")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<CampaignResponse>> launchCampaign(
            @PathVariable long id,
            @Valid @RequestBody LaunchCampaignRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Certification campaign launched", service.launchCampaign(id, request, actor)));
    }

    @PostMapping("/campaigns/{id}/complete")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<CampaignResponse>> completeCampaign(
            @PathVariable long id,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Certification campaign completed", service.completeCampaign(id, actor)));
    }

    @GetMapping("/campaigns/{id}/items")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<CertificationItemResponse>>> listItems(
            @PathVariable long id,
            @RequestParam(required = false) ReviewDecision decision,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Certification items retrieved",
                service.listItems(id, decision, page, size, actor)));
    }

    @PostMapping("/items/{itemId}/decide")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<CertificationItemResponse>> decideItem(
            @PathVariable long itemId,
            @Valid @RequestBody ItemDecisionRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Certification decision recorded", service.decideItem(itemId, request, actor)));
    }

    @PostMapping("/items/bulk-decide")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<List<CertificationItemResponse>>> bulkDecide(
            @Valid @RequestBody BulkDecisionRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Bulk certification decisions recorded", service.bulkDecide(request, actor)));
    }

    @GetMapping("/campaigns/{id}/history")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<CertificationHistoryResponse>>> history(
            @PathVariable long id,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Certification history retrieved", service.history(id, actor)));
    }

    @PostMapping("/campaigns/process-overdue")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN')")
    public ResponseEntity<ApiResponse<Integer>> processOverdue() {
        return ResponseEntity.ok(ApiResponse.success("Overdue certifications processed",
                service.processScheduledAndOverdue(Instant.now())));
    }
}
