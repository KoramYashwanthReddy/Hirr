package com.hyrrapp.modules.support.incident.review.service;

import com.hyrrapp.modules.support.incident.review.dto.CreateReviewFindingRequest;
import com.hyrrapp.modules.support.incident.review.dto.ReviewFindingResponse;
import com.hyrrapp.modules.support.incident.review.dto.UpdateReviewFindingRequest;

import java.util.List;

public interface ReviewFindingService {

    ReviewFindingResponse createFinding(Long reviewId, CreateReviewFindingRequest request, String actorUserId);

    ReviewFindingResponse updateFinding(Long reviewId, Long findingId, UpdateReviewFindingRequest request, String actorUserId);

    ReviewFindingResponse getFindingById(Long reviewId, Long findingId);

    List<ReviewFindingResponse> listFindings(Long reviewId);

    void deleteFinding(Long reviewId, Long findingId, String actorUserId);
}

