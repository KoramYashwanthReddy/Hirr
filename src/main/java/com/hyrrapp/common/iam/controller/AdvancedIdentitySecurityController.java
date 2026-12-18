package com.hyrrapp.common.iam.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.iam.dto.*;
import com.hyrrapp.common.iam.service.AdvancedIdentitySecurityService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import com.hyrrapp.modules.auth.service.AuthenticatorService;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/iam-security")
@RequiredArgsConstructor
public class AdvancedIdentitySecurityController {

    private final AdvancedIdentitySecurityService iamSecurityService;
    private final AuthenticatorService authenticatorService;

    @GetMapping("/catalog")
    @PreAuthorize("@supportSecurityEvaluator.canViewIamSecurityDashboard()")
    public ResponseEntity<ApiResponse<IamSecurityCatalogDto>> getCatalog() {
        log.info("Fetching Module 122 Advanced Identity Security & Privileged Access catalog");
        IamSecurityCatalogDto catalog = iamSecurityService.getCatalog();
        return ResponseEntity.ok(ApiResponse.success("IAM security catalog retrieved successfully", catalog));
    }

    @GetMapping("/summary")
    @PreAuthorize("@supportSecurityEvaluator.canViewIamSecurityDashboard()")
    public ResponseEntity<ApiResponse<IamSecuritySummaryDto>> getSummary() {
        log.info("Fetching IAM security summary and privileged operation metrics");
        IamSecuritySummaryDto summary = iamSecurityService.getSummary();
        return ResponseEntity.ok(ApiResponse.success("IAM security summary retrieved successfully", summary));
    }

    @GetMapping("/policies")
    @PreAuthorize("@supportSecurityEvaluator.canViewIamSecurityDashboard()")
    public ResponseEntity<ApiResponse<List<PrivilegedOperationPolicyDto>>> getPolicies() {
        log.info("Fetching privileged operation policies");
        List<PrivilegedOperationPolicyDto> policies = iamSecurityService.getPolicies();
        return ResponseEntity.ok(ApiResponse.success("Privileged operation policies retrieved successfully", policies));
    }

    @PostMapping("/step-up/initiate")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<StepUpAuthTokenDto>> initiateStepUp(
            @Valid @RequestBody StepUpReauthChallengeRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("Initiating step-up reauthentication challenge for user [{}] with scope [{}]",
                principal != null ? principal.getUsername() : "anonymous", request.getOperationScope());
        StepUpAuthTokenDto token = iamSecurityService.initiateStepUpReauth(request.getOperationScope(), principal);
        return ResponseEntity.ok(ApiResponse.success("Step-up reauthentication challenge initiated", token));
    }

    @PostMapping("/step-up/verify")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<StepUpAuthTokenDto>> verifyStepUp(
            @Valid @RequestBody StepUpReauthVerifyRequest request,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest httpRequest) {
        String clientIp = httpRequest != null ? httpRequest.getRemoteAddr() : "unknown";
        log.info("Verifying step-up reauthentication for user [{}] with scope [{}] from IP [{}]",
                principal != null ? principal.getUsername() : "anonymous", request.getOperationScope(), clientIp);
        StepUpAuthTokenDto token = iamSecurityService.verifyStepUpReauth(request, principal, clientIp);
        return ResponseEntity.ok(ApiResponse.success("Step-up reauthentication verified successfully", token));
    }

    @PostMapping("/privileged-access/request")
    @PreAuthorize("@supportSecurityEvaluator.canManagePrivilegedAccess()")
    public ResponseEntity<ApiResponse<PrivilegedAccessRequestDto>> requestPrivilegedAccess(
            @Valid @RequestBody CreatePrivilegedAccessRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("Privileged access request submitted by [{}] for target [{}] role [{}]",
                principal != null ? principal.getUsername() : "system", request.getTargetUserEmail(), request.getRequestedRole());
        PrivilegedAccessRequestDto dto = iamSecurityService.requestPrivilegedAccess(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Privileged access request submitted successfully", dto));
    }

    @PostMapping("/privileged-access/approve/{requestId}")
    @PreAuthorize("@supportSecurityEvaluator.canApprovePrivilegedAccess()")
    public ResponseEntity<ApiResponse<PrivilegedAccessRequestDto>> approvePrivilegedAccess(
            @PathVariable String requestId,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("Privileged access request [{}] approval attempted by [{}]",
                requestId, principal != null ? principal.getUsername() : "system");
        PrivilegedAccessRequestDto dto = iamSecurityService.approvePrivilegedAccess(requestId, principal);
        return ResponseEntity.ok(ApiResponse.success("Privileged access request approved successfully", dto));
    }

    @PostMapping("/privileged-access/recover-lost-authenticator/{requestId}/{targetUserId}")
    @PreAuthorize("@supportSecurityEvaluator.canApprovePrivilegedAccess()")
    public ResponseEntity<ApiResponse<Void>> recoverLostAuthenticator(
            @PathVariable String requestId,
            @PathVariable Long targetUserId,
            @AuthenticationPrincipal UserPrincipal principal) {
        // Approval is deliberately performed immediately before the destructive action; the
        // existing IAM request row supplies dual-control scope, optimistic versioning and audit.
        iamSecurityService.approvePrivilegedAccess(requestId, principal);
        authenticatorService.recoverLostFactor(targetUserId, requestId);
        return ResponseEntity.ok(ApiResponse.success("Lost authenticator revoked; re-enrollment is required", null));
    }

    @PostMapping("/roles/assign-privileged")
    @PreAuthorize("@supportSecurityEvaluator.canManagePrivilegedAccess()")
    public ResponseEntity<ApiResponse<Void>> assignPrivilegedRole(
            @Valid @RequestBody PrivilegedRoleAssignmentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("Assigning privileged role [{}] to target [{}] by [{}]",
                request.getNewRole(), request.getTargetUserEmail(), principal != null ? principal.getUsername() : "system");
        iamSecurityService.assignPrivilegedRole(request, principal);
        return ResponseEntity.ok(ApiResponse.success("Privileged role assigned successfully and sessions invalidated", null));
    }

    @GetMapping("/audit-ledger")
    @PreAuthorize("@supportSecurityEvaluator.canViewIamSecurityDashboard()")
    public ResponseEntity<ApiResponse<List<IamSecurityAuditDto>>> getAuditLedger() {
        log.info("Fetching immutable cryptographic IAM security audit ledger");
        List<IamSecurityAuditDto> ledger = iamSecurityService.getAuditLedger();
        return ResponseEntity.ok(ApiResponse.success("IAM security audit ledger retrieved successfully", ledger));
    }

    @GetMapping("/user-profile/{userId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewIamSecurityDashboard()")
    public ResponseEntity<ApiResponse<UserSecurityProfileDto>> getUserSecurityProfile(
            @PathVariable Long userId) {
        log.info("Fetching extended user security profile for userId={}", userId);
        UserSecurityProfileDto profile = iamSecurityService.getUserSecurityProfile(userId);
        return ResponseEntity.ok(ApiResponse.success("User security profile retrieved successfully", profile));
    }
}

