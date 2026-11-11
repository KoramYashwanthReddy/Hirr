package com.hyrrapp.modules.referral.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Set;

/**
 * Authoritative lifecycle status model for HirrApp Module 10 & Module 18:
 * Enterprise Referral Campaign Lifecycle Management & Approval Governance.
 * Enforces explicit finite state transitions, policy approval gates, and terminal state invariants.
 */
@Getter
@RequiredArgsConstructor
public enum ReferralCampaignStatus {

    /**
     * Campaign is being prepared. Permitted fields can be edited.
     * Cannot receive active referral traffic.
     */
    DRAFT(
            "Draft",
            "Campaign is in draft state and being authored. Inactive to referrers.",
            true,   // editable
            false,  // acceptsTraffic
            false   // terminal
    ),

    /**
     * Campaign has been submitted for policy and administrative review.
     * Locked from arbitrary edits pending approval or rejection.
     */
    PENDING_APPROVAL(
            "Pending Approval",
            "Campaign is awaiting administrative review and eligibility policy evaluation.",
            false,
            false,
            false
    ),

    /**
     * Campaign has been formally approved by an authorized reviewer.
     * Ready for immediate activation or scheduled release.
     */
    APPROVED(
            "Approved",
            "Campaign approved by authorized reviewer and qualified for activation or scheduling.",
            false,
            false,
            false
    ),

    /**
     * Campaign was rejected during administrative review.
     * Editable so the campaign creator can address objections and resubmit.
     */
    REJECTED(
            "Rejected",
            "Campaign rejected during review with documented reason. Editable for revision and resubmission.",
            true,
            false,
            false
    ),

    /**
     * Campaign is configured for future activation time.
     * Becomes active automatically when scheduled start date arrives or upon manual override.
     */
    SCHEDULED(
            "Scheduled",
            "Campaign is scheduled for future activation. Inactive until scheduled start date.",
            true,
            false,
            false
    ),

    /**
     * Campaign is open for eligible referral activity, tracking links, and submissions.
     */
    ACTIVE(
            "Active",
            "Campaign is active, public to eligible referrers, and accepting candidate submissions.",
            false,
            true,
            false
    ),

    /**
     * Campaign activity is temporarily suspended.
     * History is preserved, and can resume upon reactivation validation.
     */
    PAUSED(
            "Paused",
            "Campaign is temporarily paused. Existing referrals preserved; new submissions halted.",
            false,
            false,
            false
    ),

    /**
     * Campaign is administratively suspended by authorized policy or administrator.
     * Prohibits new links, referrals, and budget allocations while preserving existing records.
     */
    SUSPENDED(
            "Suspended",
            "Campaign is administratively suspended. Prohibits new activity while preserving obligations.",
            false,
            false,
            false
    ),

    /**
     * Campaign has reached its scheduled end date or was explicitly completed.
     * Retains attribution and reward obligations; closed to new submissions.
     */
    CLOSED(
            "Closed",
            "Campaign has reached completion and is closed to new referral submissions.",
            false,
            false,
            false
    ),

    /**
     * Campaign terminated early due to policy, budget, or administrative cancellation.
     * Preserves audit trail and previously committed rewards.
     */
    CANCELLED(
            "Cancelled",
            "Campaign was cancelled prior to natural completion. Requires mandatory justification.",
            false,
            false,
            false
    ),

    /**
     * Archived for immutable historical record retention and reporting.
     * Terminal state; cannot be reactivated or edited.
     */
    ARCHIVED(
            "Archived",
            "Campaign is archived for compliance and historical audit. Terminal state.",
            false,
            false,
            true
    );

    private final String displayName;
    private final String description;
    private final boolean fullyEditable;
    private final boolean acceptsTraffic;
    private final boolean terminal;

    /**
     * Determines whether transitioning from this status to target status is permitted.
     */
    public boolean canTransitionTo(ReferralCampaignStatus target) {
        if (target == null || this == target) {
            return false;
        }

        return switch (this) {
            case DRAFT -> target == PENDING_APPROVAL || target == SCHEDULED || target == ACTIVE || target == CANCELLED;
            case PENDING_APPROVAL -> target == APPROVED || target == REJECTED || target == CANCELLED;
            case APPROVED -> target == SCHEDULED || target == ACTIVE || target == CANCELLED;
            case REJECTED -> target == DRAFT || target == PENDING_APPROVAL || target == CANCELLED;
            case SCHEDULED -> target == ACTIVE || target == PAUSED || target == SUSPENDED || target == CANCELLED;
            case ACTIVE -> target == PAUSED || target == SUSPENDED || target == CLOSED || target == CANCELLED;
            case PAUSED -> target == ACTIVE || target == SUSPENDED || target == CLOSED || target == CANCELLED;
            case SUSPENDED -> target == ACTIVE || target == CLOSED || target == CANCELLED;
            case CLOSED -> target == ARCHIVED;
            case CANCELLED -> target == ARCHIVED;
            case ARCHIVED -> false; // Terminal state - no transitions allowed
        };
    }

    /**
     * Returns the set of all allowed target statuses from the current status.
     */
    public Set<ReferralCampaignStatus> getAllowedNextStatuses() {
        return switch (this) {
            case DRAFT -> Set.of(PENDING_APPROVAL, SCHEDULED, ACTIVE, CANCELLED);
            case PENDING_APPROVAL -> Set.of(APPROVED, REJECTED, CANCELLED);
            case APPROVED -> Set.of(SCHEDULED, ACTIVE, CANCELLED);
            case REJECTED -> Set.of(DRAFT, PENDING_APPROVAL, CANCELLED);
            case SCHEDULED -> Set.of(ACTIVE, PAUSED, SUSPENDED, CANCELLED);
            case ACTIVE -> Set.of(PAUSED, SUSPENDED, CLOSED, CANCELLED);
            case PAUSED -> Set.of(ACTIVE, SUSPENDED, CLOSED, CANCELLED);
            case SUSPENDED -> Set.of(ACTIVE, CLOSED, CANCELLED);
            case CLOSED -> Set.of(ARCHIVED);
            case CANCELLED -> Set.of(ARCHIVED);
            case ARCHIVED -> Set.of();
        };
    }
}
