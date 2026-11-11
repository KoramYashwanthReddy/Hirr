package com.hyrrapp.modules.referral.recovery.service;

import com.hyrrapp.modules.referral.dto.ReferralCampaignDto;
import com.hyrrapp.modules.referral.recovery.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

public interface CampaignSuspensionAndRecoveryService {

    ReferralCampaignDto suspendCampaign(Long companyId, Long campaignId, SuspendCampaignRequest request, Authentication authentication);

    ReferralCampaignDto resumeCampaign(Long companyId, Long campaignId, ResumeCampaignRequest request, Authentication authentication);

    CampaignCancellationStatusDto cancelCampaign(Long companyId, Long campaignId, CancelCampaignRequest request, Authentication authentication);

    CampaignCancellationStatusDto getCancellationStatus(Long companyId, Long campaignId, Authentication authentication);

    RecoverableBudgetDto getRecoverableBudget(Long companyId, Long campaignId, Authentication authentication);

    CampaignBudgetRecoveryDto recoverUnusedBudget(Long companyId, Long campaignId, RecoverUnusedBudgetRequest request, Authentication authentication);

    Page<CampaignBudgetRecoveryDto> listRecoveries(Long companyId, Long campaignId, Pageable pageable, Authentication authentication);
}

