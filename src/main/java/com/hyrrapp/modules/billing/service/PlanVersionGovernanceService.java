package com.hyrrapp.modules.billing.service;

import com.hyrrapp.modules.billing.dto.PlanVersionDto;
import com.hyrrapp.modules.billing.dto.publishing.*;
import com.hyrrapp.modules.billing.planbuilder.dto.SavePlanConfigurationRequest;

import java.util.List;

/**
 * Module 59 — Centralized Subscription Plan Configuration Governance Service.
 * Governs version lifecycles, draft updates, change diffing, 4-eyes separation of duties,
 * optimistic concurrency control, atomic propagation, and historical rollback/restoration.
 */
public interface PlanVersionGovernanceService {

    /**
     * Creates or updates a DRAFT version for a plan from a proposed feature configuration.
     * Enforces schema rules, catalog constraints, and optimistic locking against plan version.
     */
    PlanVersionDto createOrUpdateDraftVersion(Long planId, SavePlanConfigurationRequest request, String changeNotes, String actorEmail);

    /**
     * Retrieves full version metadata including features and limit snapshots.
     */
    PlanVersionDto getVersionDetails(Long planId, Long versionId);

    /**
     * Lists all chronological versions of a plan.
     */
    List<PlanVersionDto> getPlanVersionHistory(Long planId);

    /**
     * Validates a draft version against catalog invariants and returns structured issues.
     */
    PlanValidationResultDto validateVersion(Long planId, Long versionId);

    /**
     * Computes a structured difference between a draft version and the active published version,
     * assessing quota modifications, feature toggles, and subscriber impact.
     */
    PlanVersionDiffDto previewVersionDiffAndImpact(Long planId, Long draftVersionId);

    /**
     * Submits a validated draft version for formal multi-person approval.
     */
    PlanVersionDto submitForApproval(Long planId, Long versionId, String changeNotes, String actorEmail);

    /**
     * Approves a pending draft version, verifying separation of duties (author != approver).
     */
    PlanVersionDto approveVersion(Long planId, Long versionId, PlanApprovalRequest request, String actorEmail);

    /**
     * Rejects a pending draft version back to DRAFT state with rationale.
     */
    PlanVersionDto rejectVersion(Long planId, Long versionId, String reason, String actorEmail);

    /**
     * Atomically activates an approved version, superseding prior versions, updating
     * parent plan terms, copying capabilities to live baseline, invalidating cache,
     * publishing outbox domain event, and recording tamper-evident audit trail.
     */
    PlanVersionDto activateApprovedVersion(Long planId, Long versionId, Long expectedPlanVersion, String actorEmail);

    /**
     * Safe Rollback / Historical Restoration Protocol:
     * Restores a historical version by cloning its exact feature limits and configuration snapshot
     * into a new forward DRAFT version (never mutating historical records).
     */
    PlanVersionDto restoreHistoricalVersion(Long planId, Long historicalVersionId, String reason, String actorEmail);

    /**
     * Schedules publication for a validated, approved plan version at a future timestamp.
     */
    PlanVersionDto schedulePublication(Long planId, Long versionId, SchedulePublicationRequest request, String actorEmail);

    /**
     * Soft-deprecates an active plan version.
     */
    PlanVersionDto deprecateVersion(Long planId, Long versionId, String reason, String actorEmail);

    /**
     * Retires a plan version.
     */
    PlanVersionDto retireVersion(Long planId, Long versionId, String reason, String actorEmail);
}

