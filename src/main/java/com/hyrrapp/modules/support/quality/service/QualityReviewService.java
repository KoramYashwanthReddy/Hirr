package com.hyrrapp.modules.support.quality.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.quality.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface QualityReviewService {

    Page<QualityReviewDto> searchReviews(String query, String status, Long agentId, Long reviewerId, String accuracy, Long companyId, Pageable pageable);

    QualityReviewDto getReview(String reviewId);

    List<QualityReviewDto> getReviewsForTicket(String ticketReference);

    QualityReviewDto assignReview(AssignQualityReviewRequest request, UserPrincipal principal);

    QualityReviewDto saveDraft(String reviewId, SaveReviewDraftRequest request, UserPrincipal principal);

    QualityReviewDto submitReview(String reviewId, SubmitQualityReviewRequest request, UserPrincipal principal);

    QualityReviewDto approveReview(String reviewId, ApproveQualityReviewRequest request, UserPrincipal principal);

    QualityReviewDto rejectReview(String reviewId, RejectQualityReviewRequest request, UserPrincipal principal);

    List<QualityCriterionResponseDto> getCriterionResponses(String reviewId);
}

