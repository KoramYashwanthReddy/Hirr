package com.hyrrapp.common.policy.enforcement.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.communication.DelegatedUserContext;
import com.hyrrapp.common.communication.InternalServiceAuthenticationToken;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.common.policy.enforcement.PolicyEnforcementException;
import com.hyrrapp.common.policy.enforcement.adapter.DomainAdapterRegistryService;
import com.hyrrapp.common.policy.enforcement.distribution.PolicyDistributionService;
import com.hyrrapp.common.policy.enforcement.entity.DomainAdapterEntity;
import com.hyrrapp.common.policy.enforcement.entity.PolicyConsumerEntity;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.EnforcementDecision;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.EnforcementRequest;
import com.hyrrapp.common.policy.enforcement.pdp.CanonicalPolicyDecisionPoint;
import com.hyrrapp.common.policy.enforcement.pep.CanonicalPolicyEnforcementPoint;
import com.hyrrapp.common.policy.governance.PersistentPolicyGovernanceService.VerifiedReleaseSnapshot;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;

/**
 * Internal Service Authorization & Policy Distribution Endpoints (Part P & Section 357).
 * Protected by InternalServiceSecurityFilter (/internal/**) + ROLE_INTERNAL_SERVICE
 * and prevents confused-deputy privilege escalation by enforcing delegated caller identity.
 */
@RestController
@RequestMapping("/internal/v1/iam/enforcement")
@PreAuthorize("hasRole('INTERNAL_SERVICE')")
@RequiredArgsConstructor
public class InternalEnforcementController {

    private final CanonicalPolicyDecisionPoint pdp;
    private final CanonicalPolicyEnforcementPoint pep;
    private final PolicyDistributionService distributionService;
    private final DomainAdapterRegistryService adapterRegistry;

    public record ConsumerAckRequest(
            @NotBlank String consumerId,
            @NotBlank String releaseId,
            long sequenceNumber,
            @NotBlank String manifestDigest,
            @NotBlank String evaluatorVersion,
            Long tenantId
    ) { }

    @PostMapping("/evaluate")
    public ResponseEntity<ApiResponse<EnforcementDecision>> evaluateRemote(
            @Valid @RequestBody EnforcementRequest request,
            Authentication authentication) {
        verifyServiceAndDelegatedCaller(request, authentication);
        EnforcementDecision decision = pep.enforce(request, request.legacyAuthorizedHint());
        return ResponseEntity.ok(ApiResponse.success("Remote canonical authorization evaluated", decision));
    }

    @GetMapping("/snapshots/active")
    public ResponseEntity<ApiResponse<VerifiedReleaseSnapshot>> getActiveSnapshot(
            @RequestParam(required = false) Long tenantId,
            Authentication authentication) {
        requireInternalToken(authentication);
        VerifiedReleaseSnapshot snapshot = distributionService.requireVerifiedSnapshotForEnforcement(tenantId);
        return ResponseEntity.ok(ApiResponse.success("Active verified policy snapshot retrieved", snapshot));
    }

    @PostMapping("/consumers/acknowledge")
    public ResponseEntity<ApiResponse<PolicyConsumerEntity>> acknowledge(
            @Valid @RequestBody ConsumerAckRequest request,
            Authentication authentication) {
        requireInternalToken(authentication);
        PolicyConsumerEntity acked = distributionService.acknowledgeRelease(
                request.consumerId(), request.releaseId(), request.sequenceNumber(),
                request.manifestDigest(), request.evaluatorVersion(), request.tenantId());
        return ResponseEntity.ok(ApiResponse.success("Consumer release acknowledged", acked));
    }

    @GetMapping("/adapters/{adapterId}/compatibility")
    public ResponseEntity<ApiResponse<DomainAdapterEntity>> verifyAdapterCompatibility(
            @PathVariable String adapterId,
            Authentication authentication) {
        InternalServiceAuthenticationToken token = requireInternalToken(authentication);
        DomainAdapterEntity adapter = adapterRegistry.validateCompatibility(adapterId, token.getCallerService());
        return ResponseEntity.ok(ApiResponse.success("Adapter compatibility verified", adapter));
    }

    private InternalServiceAuthenticationToken requireInternalToken(Authentication authentication) {
        if (!(authentication instanceof InternalServiceAuthenticationToken token) || !token.isAuthenticated()) {
            throw PolicyEnforcementException.forbidden(ErrorCode.ACCESS_DENIED,
                    "Verified internal service identity is required");
        }
        return token;
    }

    private void verifyServiceAndDelegatedCaller(EnforcementRequest request, Authentication authentication) {
        InternalServiceAuthenticationToken token = requireInternalToken(authentication);
        // Confused deputy prevention: an internal service must never substitute its own identity
        // for an unverified or mismatched delegated user context.
        DelegatedUserContext delegated = token.getDelegatedUserContext();
        if (delegated != null && delegated.getUserId() != null) {
            if (!Objects.equals(delegated.getUserId(), request.authenticatedPrincipalId())) {
                throw PolicyEnforcementException.forbidden(ErrorCode.ACCESS_DENIED,
                        "Confused deputy blocked: delegated user ID mismatches enforcement request principal");
            }
            if (delegated.getTenantId() != null && request.tenantId() != null
                    && !Objects.equals(delegated.getTenantId(), String.valueOf(request.tenantId()))) {
                throw PolicyEnforcementException.forbidden(ErrorCode.ACCESS_DENIED,
                        "Confused deputy blocked: delegated tenant mismatches enforcement request tenant");
            }
        }
        Long internalTenant = InternalTenantContext.getCompanyId();
        if (internalTenant != null && request.tenantId() != null && !Objects.equals(internalTenant, request.tenantId())) {
            throw PolicyEnforcementException.forbidden(ErrorCode.ACCESS_DENIED,
                    "Internal tenant context mismatch");
        }
    }
}
