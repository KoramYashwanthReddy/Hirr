package com.hyrrapp.modules.support.quality.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.quality.dto.AdjudicateDisputeRequest;
import com.hyrrapp.modules.support.quality.dto.CreateReviewDisputeRequest;
import com.hyrrapp.modules.support.quality.dto.QualityReviewDisputeDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface QualityReviewDisputeService {

    Page<QualityReviewDisputeDto> searchDisputes(String status, Long agentId, Pageable pageable);

    QualityReviewDisputeDto getDispute(String disputeId);

    List<QualityReviewDisputeDto> getDisputesForReview(String reviewId);

    QualityReviewDisputeDto submitDispute(String reviewId, CreateReviewDisputeRequest request, UserPrincipal principal);

    QualityReviewDisputeDto adjudicateDispute(String disputeId, AdjudicateDisputeRequest request, UserPrincipal principal);
}

