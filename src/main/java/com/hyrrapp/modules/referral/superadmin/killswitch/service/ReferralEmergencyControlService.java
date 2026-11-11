package com.hyrrapp.modules.referral.superadmin.killswitch.service;

import com.hyrrapp.modules.referral.superadmin.killswitch.dto.*;
import com.hyrrapp.modules.referral.superadmin.killswitch.model.EmergencyControlScope;
import com.hyrrapp.modules.referral.superadmin.killswitch.model.ReferralEmergencyControlType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.util.List;

/**
 * Service interface for Module 85: Emergency Referral Suspension & Credit Issuance Kill-Switch Management.
 */
public interface ReferralEmergencyControlService {

    // =========================================================================
    // 1. DASHBOARD & STATUS QUERIES
    // =========================================================================

    EmergencyControlsSummaryDto getControlsSummary();

    List<EmergencyControlStatusDto> getAllControls();

    EmergencyControlStatusDto getControl(Long controlId);

    EmergencyControlImpactDto previewImpact(
            ReferralEmergencyControlType controlType,
            EmergencyControlScope scope,
            Long targetCampaignId
    );

    Page<EmergencyControlAuditDto> getControlAuditHistory(Pageable pageable);

    // =========================================================================
    // 2. PRIVILEGED ADMINISTRATIVE ACTIONS
    // =========================================================================

    EmergencyControlStatusDto activateControl(
            ActivateEmergencyControlRequest request,
            Authentication authentication
    );

    EmergencyControlStatusDto deactivateControl(
            Long controlId,
            DeactivateEmergencyControlRequest request,
            Authentication authentication
    );

    // =========================================================================
    // 3. AUTHORITATIVE BUSINESS ENFORCEMENT & GUARDS
    // =========================================================================

    /**
     * Authoritative guard: throws {@link com.hyrrapp.modules.referral.superadmin.killswitch.exception.ReferralEmergencySuspensionException}
     * if the requested operation is currently suspended by an active kill-switch control.
     */
    void assertOperationAllowed(ReferralEmergencyControlType operationType, Long campaignId);

    /**
     * Returns true if the operation is blocked by global suspension or operation-specific control.
     */
    boolean isOperationSuspended(ReferralEmergencyControlType operationType, Long campaignId);

    boolean isGlobalSuspensionActive();

    boolean isSubmissionsSuspended(Long campaignId);

    boolean isQualificationSuspended();

    boolean isCreditIssuanceSuspended();

    boolean isBackgroundProcessingSuspended();
}

