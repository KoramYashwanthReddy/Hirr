package com.hyrrapp.modules.referral.lifecycle.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.lifecycle.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

/**
 * Service contract for Module 31: Referral Lifecycle State Machine & Transition Validation.
 */
public interface ReferralLifecycleService {

    /**
     * Retrieves the current lifecycle state, terminal status, version, and permitted next transitions.
     */
    ReferralLifecycleStateDto getLifecycleState(Long referralSubmissionId, UserPrincipal principal);

    /**
     * Returns the advisory list of transitions permitted for the authenticated actor from the current state.
     */
    List<AvailableTransitionDto> getAvailableTransitions(Long referralSubmissionId, UserPrincipal principal);

    /**
     * Executes a validated state transition on the referral.
     */
    ReferralTransitionResultDto executeTransition(Long referralSubmissionId, ExecuteTransitionRequest request, UserPrincipal principal);

    /**
     * Executes an administrative correction or terminal state reopening with mandatory reason.
     */
    ReferralTransitionResultDto executeAdminOverride(Long referralSubmissionId, AdminLifecycleOverrideRequest request, UserPrincipal principal);

    /**
     * Retrieves paginated immutable transition history for a referral.
     */
    Page<ReferralLifecycleHistoryDto> getTransitionHistory(Long referralSubmissionId, Pageable pageable, UserPrincipal principal);
}

