package com.hyrrapp.modules.referral.budget.dto;

import com.hyrrapp.modules.referral.budget.entity.CampaignBountyReservationEntity;
import com.hyrrapp.modules.referral.budget.entity.CampaignReferralBudgetEntity;
import com.hyrrapp.modules.referral.funding.entity.CompanyReferralFundingAccountEntity;

public record LockedFinancialHierarchy(
        CompanyReferralFundingAccountEntity fundingAccount,
        CampaignReferralBudgetEntity budget,
        CampaignBountyReservationEntity reservation
) {
}

