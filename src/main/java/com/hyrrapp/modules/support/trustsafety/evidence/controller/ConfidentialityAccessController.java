package com.hyrrapp.modules.support.trustsafety.evidence.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.trustsafety.evidence.dto.AccessGrantResponse;
import com.hyrrapp.modules.support.trustsafety.evidence.dto.CreateAccessGrantRequest;
import com.hyrrapp.modules.support.trustsafety.evidence.dto.RevokeAccessGrantRequest;
import com.hyrrapp.modules.support.trustsafety.evidence.service.ConfidentialityAccessService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/trust-safety/access-grants")
@RequiredArgsConstructor
public class ConfidentialityAccessController {

    private final ConfidentialityAccessService accessService;

    @PostMapping("/investigations/{investigationId}")
    @PreAuthorize("@supportSecurityEvaluator.canManageAccessGrants()")
    public ResponseEntity<ApiResponse<AccessGrantResponse>> createAccessGrant(
            @PathVariable Long investigationId,
            @Valid @RequestBody CreateAccessGrantRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        AccessGrantResponse response = accessService.createAccessGrant(investigationId, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Access grant issued successfully", response));
    }

    @GetMapping("/investigations/{investigationId}")
    public ResponseEntity<ApiResponse<List<AccessGrantResponse>>> getGrantsByInvestigation(
            @PathVariable Long investigationId,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<AccessGrantResponse> list = accessService.getGrantsByInvestigationId(investigationId, principal);
        return ResponseEntity.ok(ApiResponse.success(list));
    }

    @PostMapping("/{grantId}/revoke")
    @PreAuthorize("@supportSecurityEvaluator.canManageAccessGrants()")
    public ResponseEntity<ApiResponse<AccessGrantResponse>> revokeAccessGrant(
            @PathVariable Long grantId,
            @Valid @RequestBody RevokeAccessGrantRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        AccessGrantResponse response = accessService.revokeAccessGrant(grantId, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Access grant revoked", response));
    }
}

