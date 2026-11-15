package com.hyrrapp.modules.support.incident.review.service;

import com.hyrrapp.modules.support.incident.review.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface PostIncidentReviewService {

    PostIncidentReviewResponse createReview(CreatePostIncidentReviewRequest request, String actorUserId);

    PostIncidentReviewResponse getReviewById(Long id);

    PostIncidentReviewResponse getReviewByReference(String reference);

    PostIncidentReviewResponse getReviewByIncidentId(Long incidentId);

    Page<PostIncidentReviewResponse> listReviews(String status, Long incidentId, String search, Pageable pageable);

    PostIncidentReviewResponse updateReview(Long id, UpdatePostIncidentReviewRequest request, String actorUserId);

    PostIncidentReviewResponse assignReviewLead(Long id, AssignReviewLeadRequest request, String actorUserId);

    PostIncidentReviewResponse updateReviewStatus(Long id, String newStatus, String reason, String actorUserId);

    PostIncidentReviewResponse closeReview(Long id, ClosePostIncidentReviewRequest request, String actorUserId);

    ReviewClosureEligibilityResponse evaluateClosureEligibility(Long id);

    PostIncidentReviewWorkspaceMetricsResponse getWorkspaceMetrics();

    List<ReviewParticipantResponse> listParticipants(Long reviewId);

    ReviewParticipantResponse addParticipant(Long reviewId, AddReviewParticipantRequest request, String actorUserId);

    void removeParticipant(Long reviewId, Long participantId, String actorUserId);

    List<ReviewAuditLogResponse> getReviewAuditLogs(Long reviewId);
}

