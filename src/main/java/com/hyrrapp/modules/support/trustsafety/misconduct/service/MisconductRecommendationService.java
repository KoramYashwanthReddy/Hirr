package com.hyrrapp.modules.support.trustsafety.misconduct.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.trustsafety.misconduct.dto.*;

import java.util.List;

public interface MisconductRecommendationService {

    MisconductRecommendationResponse createRecommendation(Long reportId, CreateMisconductRecommendationRequest request, UserPrincipal principal);

    MisconductRecommendationResponse reviewRecommendation(Long recommendationId, ReviewMisconductRecommendationRequest request, UserPrincipal principal);

    MisconductRecommendationResponse executeRecommendation(Long recommendationId, ExecuteMisconductRecommendationRequest request, UserPrincipal principal);

    List<MisconductRecommendationResponse> getRecommendationsByReportId(Long reportId);
}
