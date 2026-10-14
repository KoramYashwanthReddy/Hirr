package com.hyrrapp.modules.integration.consent.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.consent.dto.*;
import com.hyrrapp.modules.integration.consent.model.ConsentStatus;
import com.hyrrapp.modules.integration.consent.service.IntegrationConsentService;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Enterprise REST controller for Module 13: Integration Consent and Authorization Management.
 * Enforces server-side authority, tenant isolation, and audit trail generation.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/integrations/consents")
@RequiredArgsConstructor
public class IntegrationConsentController {

    private final IntegrationConsentService consentService;

    /**
     * Creates or updates a pending consent request for an integration instance.
     */
    @PostMapping("/requests")
    public ResponseEntity<ApiResponse<ConsentResponseDto>> createConsentRequest(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateConsentRequest request) {
        validatePrincipal(principal);
        ConsentResponseDto created = consentService.createConsentRequest(principal, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Integration consent request initiated successfully", created));
    }

    /**
     * Lists consent records accessible to the authenticated caller under tenant isolation.
     */
    @GetMapping("/requests")
    public ResponseEntity<ApiResponse<Page<ConsentResponseDto>>> listConsents(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) IntegrationScope scope,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) ConsentStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        validatePrincipal(principal);
        Page<ConsentResponseDto> consents = consentService.listConsents(
                principal,
                scope,
                companyId,
                status,
                PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)), Sort.by(Sort.Direction.DESC, "createdAt"))
        );
        return ResponseEntity.ok(ApiResponse.success("Integration consents retrieved successfully", consents));
    }

    /**
     * Retrieves specific consent details by key or ID.
     */
    @GetMapping("/requests/{consentId}")
    public ResponseEntity<ApiResponse<ConsentResponseDto>> getConsent(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String consentId) {
        validatePrincipal(principal);
        ConsentResponseDto consent = consentService.getConsent(principal, consentId);
        return ResponseEntity.ok(ApiResponse.success("Consent details retrieved successfully", consent));
    }

    /**
     * Approves a pending consent request, granting requested or specified scopes.
     */
    @PostMapping("/requests/{consentId}/approve")
    public ResponseEntity<ApiResponse<ConsentResponseDto>> approveConsent(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String consentId,
            @RequestBody(required = false) ApproveConsentRequest request) {
        validatePrincipal(principal);
        ConsentResponseDto approved = consentService.approveConsent(principal, consentId, request);
        return ResponseEntity.ok(ApiResponse.success("Integration consent approved successfully", approved));
    }

    /**
     * Explicitly rejects a pending consent request.
     */
    @PostMapping("/requests/{consentId}/reject")
    public ResponseEntity<ApiResponse<ConsentResponseDto>> rejectConsent(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String consentId,
            @Valid @RequestBody RejectConsentRequest request) {
        validatePrincipal(principal);
        ConsentResponseDto rejected = consentService.rejectConsent(principal, consentId, request);
        return ResponseEntity.ok(ApiResponse.success("Integration consent rejected successfully", rejected));
    }

    /**
     * Revokes an existing consent authorization and initiates remote provider token revocation where supported.
     */
    @PostMapping("/requests/{consentId}/revoke")
    public ResponseEntity<ApiResponse<ConsentResponseDto>> revokeConsent(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String consentId,
            @Valid @RequestBody RevokeConsentRequest request) {
        validatePrincipal(principal);
        ConsentResponseDto revoked = consentService.revokeConsent(principal, consentId, request);
        return ResponseEntity.ok(ApiResponse.success("Integration consent revoked successfully", revoked));
    }

    /**
     * Renews an existing or expiring consent record, or requests scope expansion.
     */
    @PostMapping("/requests/{consentId}/renew")
    public ResponseEntity<ApiResponse<ConsentResponseDto>> renewConsent(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String consentId,
            @RequestBody(required = false) RenewConsentRequest request) {
        validatePrincipal(principal);
        ConsentResponseDto renewed = consentService.renewConsent(principal, consentId, request);
        return ResponseEntity.ok(ApiResponse.success("Integration consent renewed successfully", renewed));
    }

    /**
     * Retrieves the immutable audit and decision history for a consent record.
     */
    @GetMapping("/requests/{consentId}/history")
    public ResponseEntity<ApiResponse<List<ConsentHistoryDto>>> getConsentHistory(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String consentId) {
        validatePrincipal(principal);
        List<ConsentHistoryDto> history = consentService.getConsentHistory(principal, consentId);
        return ResponseEntity.ok(ApiResponse.success("Consent audit history retrieved successfully", history));
    }

    /**
     * Evaluates effective runtime consent authorization for an integration instance.
     */
    @GetMapping("/instances/{instanceId}/status")
    public ResponseEntity<ApiResponse<ConsentStatusEvaluationDto>> evaluateInstanceConsent(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long instanceId) {
        validatePrincipal(principal);
        ConsentStatusEvaluationDto evaluation = consentService.evaluateInstanceConsent(principal, instanceId);
        return ResponseEntity.ok(ApiResponse.success("Instance consent evaluation retrieved successfully", evaluation));
    }

    private void validatePrincipal(UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required to access integration consent management");
        }
    }
}
