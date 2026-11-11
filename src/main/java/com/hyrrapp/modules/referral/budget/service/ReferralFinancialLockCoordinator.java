package com.hyrrapp.modules.referral.budget.service;

import com.hyrrapp.modules.referral.budget.dto.LockedBudgetAndReservation;
import com.hyrrapp.modules.referral.budget.dto.LockedFinancialHierarchy;
import com.hyrrapp.modules.referral.budget.dto.LockedFundingAndBudget;
import com.hyrrapp.modules.referral.budget.entity.CampaignBountyReservationEntity;
import com.hyrrapp.modules.referral.budget.entity.CampaignReferralBudgetEntity;
import com.hyrrapp.modules.referral.funding.entity.CompanyReferralFundingAccountEntity;

import java.util.List;

public interface ReferralFinancialLockCoordinator {

    CompanyReferralFundingAccountEntity lockCompanyFundingAccount(Long companyId, String currency);

    CampaignReferralBudgetEntity lockCampaignBudget(Long companyId, Long campaignId);

    CampaignBountyReservationEntity lockReservation(Long companyId, Long campaignId, String reservationReference);

    LockedBudgetAndReservation lockBudgetAndReservation(Long companyId, Long campaignId, String reservationReference);

    LockedFundingAndBudget lockFundingAndBudget(Long companyId, Long campaignId, String currency);

    LockedFinancialHierarchy lockFundingBudgetAndReservation(Long companyId, Long campaignId, String currency, String reservationReference);

    List<CampaignReferralBudgetEntity> lockCampaignBudgetsInOrder(Long companyId, List<Long> campaignIds);

    List<CampaignBountyReservationEntity> lockReservationsInOrder(Long companyId, List<Long> reservationIds);
}

