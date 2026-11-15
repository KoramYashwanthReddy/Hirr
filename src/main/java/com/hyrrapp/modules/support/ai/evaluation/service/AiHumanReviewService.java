package com.hyrrapp.modules.support.ai.evaluation.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.ai.evaluation.dto.*;

import java.util.List;

public interface AiHumanReviewService {
    AiReviewRequestDto createReviewRequest(AiReviewRequestDto request);
    List<AiReviewRequestDto> getReviewQueue(String status, String operationType);
    AiReviewRequestDto getReview(String reviewId);
    AiReviewRequestDto assignReviewer(String reviewId, AssignReviewerRequest request, UserPrincipal principal);
    AiReviewRequestDto claimReview(String reviewId, UserPrincipal principal);
    AiReviewDecisionDto submitDecision(String reviewId, SubmitReviewDecisionRequest request, UserPrincipal principal);
    List<AiReviewDecisionDto> getReviewHistory(String reviewId);
}

