package com.hyrrapp.modules.referral.budget.dto;

import com.hyrrapp.modules.referral.budget.entity.CampaignReferralBudgetEntity;
import com.hyrrapp.modules.referral.funding.entity.CompanyReferralFundingAccountEntity;

public record LockedFundingAndBudget(
        CompanyReferralFundingAccountEntity fundingAccount,
        CampaignReferralBudgetEntity budget
) {
}

