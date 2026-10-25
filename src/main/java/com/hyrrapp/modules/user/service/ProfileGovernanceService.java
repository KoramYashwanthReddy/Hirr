package com.hyrrapp.modules.user.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.user.dto.governance.*;
import org.springframework.data.domain.Pageable;

public interface ProfileGovernanceService {

    ProfileGovernanceOverviewResponse getOverviewMetrics();

    PageResponse<GovernanceDeletionResponse> getPendingDeletions(String status, Pageable pageable);

    GovernanceDeletionResponse reviewDeletionRequest(Long requestId, ReviewDeletionRequestDto reviewDto, String operatorEmail, boolean isSuperAdmin);

    PageResponse<GovernanceCorrectionResponse> getPendingCorrections(String status, Pageable pageable);

    GovernanceCorrectionResponse reviewCorrectionRequest(Long requestId, ReviewCorrectionRequestDto reviewDto, String operatorEmail);

    ProfileCompletionStatsResponse getProfileCompletionStats();
}
