package com.hyrrapp.modules.referral.budget.dto;

import com.hyrrapp.modules.referral.budget.entity.CampaignBountyReservationEntity;
import com.hyrrapp.modules.referral.budget.entity.CampaignReferralBudgetEntity;

public record LockedBudgetAndReservation(
        CampaignReferralBudgetEntity budget,
        CampaignBountyReservationEntity reservation
) {
}

