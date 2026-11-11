package com.hyrrapp.modules.referral.budget.service;

import com.hyrrapp.modules.referral.budget.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;

public interface BudgetConsumptionAndLimitService {

    CampaignBountyReservationDto consumeReservation(Long companyId, Long campaignId, String reservationReference, ConsumeBountyReservationRequest request, Authentication authentication);

    CampaignBountyReservationDto releaseReservation(Long companyId, Long campaignId, String reservationReference, ReleaseBountyReservationRequest request, Authentication authentication);

    ExpiredReservationsSummaryDto expireStaleReservations(Long companyId, Authentication authentication);

    void checkAndEnforceReservationLimits(Long companyId, Long campaignId, BigDecimal amount, String currency);

    ReferralFinancialLimitsDto getFinancialLimits(Long companyId, Long campaignId, Authentication authentication);

    ReferralFinancialLimitsDto configureFinancialLimits(Long companyId, Long campaignId, ConfigureFinancialLimitsRequest request, Authentication authentication);

    ReferralFinancialLimitsDto setFinancialLock(Long companyId, Long campaignId, FinancialLockRequest request, Authentication authentication);

    Page<ReferralBudgetConsumptionDto> getConsumptions(Long companyId, Long campaignId, Pageable pageable, Authentication authentication);
}

