package com.hyrrapp.modules.velocity.service;

import com.hyrrapp.modules.velocity.dto.*;
import com.hyrrapp.modules.velocity.model.VelocityActivityType;
import com.hyrrapp.modules.velocity.model.VelocityEnforcementAction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Enterprise service interface for Module 23: Referral Velocity Limiting & Automated Abuse Prevention.
 * Protects referral link creation, claims, submissions, token validation, and administrative operations
 * via distributed Redis atomic counters and resilient bounded in-memory fallback.
 */
public interface ReferralVelocityService {

    /**
     * Checks rate limits and applies policy enforcement actions atomically.
     */
    VelocityDecisionDto checkVelocity(VelocityCheckRequest request);

    /** Advisory account-scope evaluation without consuming counters or recording enforcement. */
    VelocityDecisionDto checkSelfVelocity(VelocityCheckRequest request);

    /**
     * Retrieves paginated velocity policies.
     */
    Page<ReferralVelocityPolicyDto> getPolicies(Long companyId, VelocityActivityType activityType, Pageable pageable);

    /**
     * Retrieves a single velocity policy by ID.
     */
    ReferralVelocityPolicyDto getPolicyById(Long id);

    /**
     * Creates a new velocity policy.
     */
    ReferralVelocityPolicyDto createPolicy(CreateVelocityPolicyRequest request);

    /**
     * Updates an existing velocity policy.
     */
    ReferralVelocityPolicyDto updatePolicy(Long id, UpdateVelocityPolicyRequest request);

    /**
     * Toggles the active status of a velocity policy.
     */
    ReferralVelocityPolicyDto togglePolicyStatus(Long id, boolean active);

    /**
     * Retrieves aggregated velocity metrics for a company or platform.
     */
    ReferralVelocityMetricsDto getMetrics(Long companyId);

    /**
     * Retrieves paginated velocity events (audit/telemetry log).
     */
    Page<ReferralVelocityEventDto> getEvents(
            Long companyId,
            VelocityActivityType activityType,
            VelocityEnforcementAction action,
            String actorId,
            Pageable pageable
    );

    /**
     * Retrieves active or historical velocity enforcements (temporary blocks).
     */
    Page<ReferralVelocityEnforcementDto> getEnforcements(
            Long companyId,
            Boolean active,
            VelocityActivityType activityType,
            String actorId,
            Pageable pageable
    );

    /**
     * Manually releases an active velocity enforcement block.
     */
    ReferralVelocityEnforcementDto releaseEnforcement(Long id, String releasedBy, ReleaseEnforcementRequest request);
}

