package com.hyrrapp.modules.support.trustsafety.appeals.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.trustsafety.appeals.dto.RepeatAnalysisResponse;
import com.hyrrapp.modules.support.trustsafety.appeals.dto.ReviewRepeatAnalysisRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface TrustSafetyRepeatAnalysisService {

    RepeatAnalysisResponse analyzeTarget(String targetType, Long targetId, UserPrincipal principal);

    Page<RepeatAnalysisResponse> getUnreviewedRepeatAnalyses(Pageable pageable);

    RepeatAnalysisResponse recordHumanReview(Long analysisId, ReviewRepeatAnalysisRequest request, UserPrincipal principal);
}

