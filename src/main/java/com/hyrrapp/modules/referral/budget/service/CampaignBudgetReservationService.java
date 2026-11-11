package com.hyrrapp.modules.referral.budget.service;

import com.hyrrapp.modules.referral.budget.dto.*;
import com.hyrrapp.modules.referral.budget.enums.BountyReservationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

public interface CampaignBudgetReservationService {

    CampaignBudgetDto getOrCreateCampaignBudget(Long companyId, Long campaignId, String currency, Authentication authentication);

    CampaignBudgetDto getCampaignBudget(Long companyId, Long campaignId, Authentication authentication);

    CampaignBudgetAllocationDto allocateBudget(Long companyId, Long campaignId, AllocateCampaignBudgetRequest request, Authentication authentication);

    CampaignBudgetDto modifyBudget(Long companyId, Long campaignId, ModifyCampaignBudgetRequest request, Authentication authentication);

    CampaignBountyReservationDto reserveBounty(Long companyId, Long campaignId, CreateBountyReservationRequest request, Authentication authentication);

    CampaignBountyReservationDto releaseBountyReservation(Long companyId, Long campaignId, String reservationReference, ReleaseBountyReservationRequest request, Authentication authentication);

    CampaignBountyReservationDto consumeBountyReservation(Long companyId, Long campaignId, String reservationReference, ConsumeBountyReservationRequest request, Authentication authentication);

    CampaignBountyReservationDto getReservation(Long companyId, Long campaignId, String reservationReference, Authentication authentication);

    Page<CampaignBountyReservationDto> getReservations(Long companyId, Long campaignId, BountyReservationStatus status, Pageable pageable, Authentication authentication);

    Page<CampaignBudgetAllocationDto> getAllocations(Long companyId, Long campaignId, Pageable pageable, Authentication authentication);

    Page<CampaignBudgetAuditLogDto> getAuditLogs(Long companyId, Long campaignId, Pageable pageable, Authentication authentication);
}

