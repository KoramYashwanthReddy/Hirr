package com.hyrrapp.modules.referral.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Administrative decision outcomes for referral campaign review workflows.
 */
@Getter
@RequiredArgsConstructor
public enum CampaignApprovalDecision {

    SUBMITTED("Submitted", "Campaign formally submitted for review.", false),
    APPROVED("Approved", "Campaign approved by authorized reviewer.", true),
    REJECTED("Rejected", "Campaign rejected during review with documented reason.", true),
    CHANGES_REQUESTED("Changes Requested", "Reviewer requested changes prior to approval.", true);

    private final String displayName;
    private final String description;
    private final boolean terminalDecision;
}

