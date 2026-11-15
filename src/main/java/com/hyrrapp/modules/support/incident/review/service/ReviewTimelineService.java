package com.hyrrapp.modules.support.incident.review.service;

import com.hyrrapp.modules.support.incident.review.dto.AddTimelineAnnotationRequest;
import com.hyrrapp.modules.support.incident.review.dto.AttachReviewEvidenceRequest;
import com.hyrrapp.modules.support.incident.review.dto.ReviewEvidenceReferenceResponse;
import com.hyrrapp.modules.support.incident.review.dto.ReviewTimelineItemResponse;

import java.util.List;

public interface ReviewTimelineService {

    List<ReviewTimelineItemResponse> getConsolidatedTimeline(Long reviewId);

    ReviewTimelineItemResponse addTimelineAnnotation(Long reviewId, AddTimelineAnnotationRequest request, String actorUserId);

    void deleteTimelineAnnotation(Long reviewId, Long annotationId, String actorUserId);

    ReviewEvidenceReferenceResponse attachEvidence(Long reviewId, AttachReviewEvidenceRequest request, String actorUserId);

    List<ReviewEvidenceReferenceResponse> listEvidence(Long reviewId);

    void removeEvidence(Long reviewId, Long evidenceId, String actorUserId);
}

