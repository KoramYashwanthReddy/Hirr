package com.hyrrapp.modules.integration.consent.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.consent.dto.*;
import com.hyrrapp.modules.integration.consent.model.ConsentStatus;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface IntegrationConsentService {

    /**
     * Initiates a consent request for an integration instance.
     */
    ConsentResponseDto createConsentRequest(UserPrincipal principal, CreateConsentRequest request);

    /**
     * Retrieves consent details by key or numeric ID.
     */
    ConsentResponseDto getConsent(UserPrincipal principal, String consentKeyOrId);

    /**
     * Lists consent records accessible to the authenticated caller under tenant isolation.
     */
    Page<ConsentResponseDto> listConsents(
            UserPrincipal principal,
            IntegrationScope scope,
            Long companyId,
            ConsentStatus status,
            Pageable pageable);

    /**
     * Approves a pending consent request with granted scopes.
     */
    ConsentResponseDto approveConsent(UserPrincipal principal, String consentKeyOrId, ApproveConsentRequest request);

    /**
     * Explicitly rejects a pending consent request.
     */
    ConsentResponseDto rejectConsent(UserPrincipal principal, String consentKeyOrId, RejectConsentRequest request);

    /**
     * Revokes an existing consent authorization and triggers remote provider revocation where supported.
     */
    ConsentResponseDto revokeConsent(UserPrincipal principal, String consentKeyOrId, RevokeConsentRequest request);

    /**
     * Renews an existing or expiring consent record, or requests additional scopes.
     */
    ConsentResponseDto renewConsent(UserPrincipal principal, String consentKeyOrId, RenewConsentRequest request);

    /**
     * Retrieves the immutable audit and decision history for a consent record.
     */
    List<ConsentHistoryDto> getConsentHistory(UserPrincipal principal, String consentKeyOrId);

    /**
     * Evaluates effective runtime consent authorization for an integration instance.
     */
    ConsentStatusEvaluationDto evaluateInstanceConsent(UserPrincipal principal, Long instanceId);

    /**
     * Verifies whether an integration instance holds an active, non-expired consent with the required scope.
     */
    boolean hasEffectiveScope(Long instanceId, String requiredScope);

    /**
     * Identifies and marks expired consents past their validity window.
     */
    int sweepExpiredConsents();
}
