package com.hyrrapp.modules.support.security.operations.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.security.operations.dto.*;

import java.util.List;

public interface SupportAccessReviewService {

    AccessReviewCampaignDto createCampaign(CreateReviewCampaignRequest request, UserPrincipal principal);

    List<AccessReviewCampaignDto> listCampaigns(Long companyId, UserPrincipal principal);

    List<AccessReviewItemDto> listCampaignItems(String campaignId, UserPrincipal principal);

    AccessReviewItemDto submitDecision(String itemId, SubmitReviewDecisionRequest request, UserPrincipal principal);

    CampaignProgressSummaryDto getCampaignProgress(String campaignId);
}

