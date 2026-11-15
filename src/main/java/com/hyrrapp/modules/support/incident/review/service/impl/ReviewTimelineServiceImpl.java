package com.hyrrapp.modules.support.incident.review.service.impl;

import com.hyrrapp.modules.support.incident.entity.MajorIncidentTimelineEventEntity;
import com.hyrrapp.modules.support.incident.repository.MajorIncidentTimelineEventRepository;
import com.hyrrapp.modules.support.incident.review.dto.AddTimelineAnnotationRequest;
import com.hyrrapp.modules.support.incident.review.dto.AttachReviewEvidenceRequest;
import com.hyrrapp.modules.support.incident.review.dto.ReviewEvidenceReferenceResponse;
import com.hyrrapp.modules.support.incident.review.dto.ReviewTimelineItemResponse;
import com.hyrrapp.modules.support.incident.review.entity.PostIncidentReviewEntity;
import com.hyrrapp.modules.support.incident.review.entity.ReviewAuditLogEntity;
import com.hyrrapp.modules.support.incident.review.entity.ReviewEvidenceReferenceEntity;
import com.hyrrapp.modules.support.incident.review.entity.ReviewTimelineAnnotationEntity;
import com.hyrrapp.modules.support.incident.review.repository.PostIncidentReviewRepository;
import com.hyrrapp.modules.support.incident.review.repository.ReviewAuditLogRepository;
import com.hyrrapp.modules.support.incident.review.repository.ReviewEvidenceReferenceRepository;
import com.hyrrapp.modules.support.incident.review.repository.ReviewTimelineAnnotationRepository;
import com.hyrrapp.modules.support.incident.review.service.ReviewTimelineService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.Year;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReviewTimelineServiceImpl implements ReviewTimelineService {

    private final ReviewTimelineAnnotationRepository timelineAnnotationRepository;
    private final ReviewEvidenceReferenceRepository evidenceRepository;
    private final PostIncidentReviewRepository reviewRepository;
    private final ReviewAuditLogRepository auditLogRepository;

    @Autowired(required = false)
    private MajorIncidentTimelineEventRepository incidentTimelineRepository;

    @Override
    @Transactional(readOnly = true)
    public List<ReviewTimelineItemResponse> getConsolidatedTimeline(Long reviewId) {
        PostIncidentReviewEntity review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("Post-Incident Review not found with id: " + reviewId));

        List<ReviewTimelineItemResponse> items = new ArrayList<>();

        // 1. Pull system facts from Module 76 MajorIncidentTimelineEventRepository if available
        if (incidentTimelineRepository != null && review.getIncidentId() != null) {
            try {
                List<MajorIncidentTimelineEventEntity> incidentEvents =
                        incidentTimelineRepository.findByIncidentIdOrderByOccurredAtAsc(review.getIncidentId());
                for (MajorIncidentTimelineEventEntity e : incidentEvents) {
                    items.add(ReviewTimelineItemResponse.builder()
                            .id(e.getId())
                            .reviewId(reviewId)
                            .timestamp(e.getOccurredAt())
                            .eventSource("INCIDENT_TIMELINE")
                            .sourceReferenceId(review.getIncidentReference() + "-EVT-" + e.getId())
                            .annotationType("SYSTEM_FACT")
                            .title(e.getEventType())
                            .description(e.getEventSummary())
                            .isMilestone(false)
                            .createdByUserId(e.getActorId())
                            .createdAt(e.getOccurredAt())
                            .build());
                }
            } catch (Exception ex) {
                log.warn("Could not retrieve upstream incident timeline events for review {}: {}", reviewId, ex.getMessage());
            }
        }

        // 2. Pull review timeline annotations
        List<ReviewTimelineAnnotationEntity> annotations =
                timelineAnnotationRepository.findByReviewIdOrderByEventTimestampAsc(reviewId);
        for (ReviewTimelineAnnotationEntity a : annotations) {
            items.add(ReviewTimelineItemResponse.builder()
                    .id(a.getId())
                    .reviewId(a.getReviewId())
                    .timestamp(a.getEventTimestamp())
                    .eventSource(a.getSourceType())
                    .sourceReferenceId(a.getSourceReference())
                    .annotationType(a.getAnnotationType())
                    .title(a.getTitle())
                    .description(a.getDescription())
                    .isMilestone(a.getIsMilestone())
                    .createdByUserId(a.getAuthorUserId())
                    .createdAt(a.getCreatedAt())
                    .build());
        }

        // 3. Sort chronologically
        items.sort(Comparator.comparing(ReviewTimelineItemResponse::getTimestamp, Comparator.nullsLast(Comparator.naturalOrder())));

        return items;
    }

    @Override
    @Transactional
    public ReviewTimelineItemResponse addTimelineAnnotation(Long reviewId, AddTimelineAnnotationRequest request, String actorUserId) {
        PostIncidentReviewEntity review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("Post-Incident Review not found with id: " + reviewId));

        ReviewTimelineAnnotationEntity annotation = ReviewTimelineAnnotationEntity.builder()
                .reviewId(review.getId())
                .reviewReference(review.getReviewReference())
                .eventTimestamp(request.getTimestamp())
                .sourceType(request.getEventSource() != null ? request.getEventSource().toUpperCase() : "MANUAL_ANNOTATION")
                .sourceReference(request.getSourceReferenceId())
                .annotationType(request.getAnnotationType() != null ? request.getAnnotationType().toUpperCase() : "OBSERVATION")
                .title(request.getTitle())
                .description(request.getDescription() != null ? request.getDescription() : "")
                .isMilestone(Boolean.TRUE.equals(request.getIsMilestone()))
                .isReviewerObservation(!"SYSTEM_FACT".equalsIgnoreCase(request.getAnnotationType()))
                .authorUserId(actorUserId)
                .authorName(actorUserId != null ? actorUserId : "Reviewer")
                .build();

        ReviewTimelineAnnotationEntity saved = timelineAnnotationRepository.save(annotation);

        recordAudit(review.getId(), "TIMELINE_ANNOTATION_ADDED", "ReviewTimelineAnnotation", saved.getId(),
                "Added timeline annotation: " + saved.getTitle() + " (" + saved.getAnnotationType() + ")",
                null, saved.getAnnotationType(), actorUserId);

        return ReviewTimelineItemResponse.builder()
                .id(saved.getId())
                .reviewId(saved.getReviewId())
                .timestamp(saved.getEventTimestamp())
                .eventSource(saved.getSourceType())
                .sourceReferenceId(saved.getSourceReference())
                .annotationType(saved.getAnnotationType())
                .title(saved.getTitle())
                .description(saved.getDescription())
                .isMilestone(saved.getIsMilestone())
                .createdByUserId(saved.getAuthorUserId())
                .createdAt(saved.getCreatedAt())
                .build();
    }

    @Override
    @Transactional
    public void deleteTimelineAnnotation(Long reviewId, Long annotationId, String actorUserId) {
        ReviewTimelineAnnotationEntity annotation = timelineAnnotationRepository.findById(annotationId)
                .orElseThrow(() -> new IllegalArgumentException("Timeline annotation not found with id: " + annotationId));

        if (!annotation.getReviewId().equals(reviewId)) {
            throw new IllegalArgumentException("Annotation does not belong to review id: " + reviewId);
        }

        timelineAnnotationRepository.delete(annotation);

        recordAudit(reviewId, "TIMELINE_ANNOTATION_DELETED", "ReviewTimelineAnnotation", annotationId,
                "Deleted timeline annotation: " + annotation.getTitle(), annotation.getAnnotationType(), null, actorUserId);
    }

    @Override
    @Transactional
    public ReviewEvidenceReferenceResponse attachEvidence(Long reviewId, AttachReviewEvidenceRequest request, String actorUserId) {
        PostIncidentReviewEntity review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("Post-Incident Review not found with id: " + reviewId));

        int year = Year.now().getValue();
        long nextVal = evidenceRepository.count() + 1;
        String reference = String.format("EVD-%d-%04d", year, nextVal);

        int suffix = 1;
        while (evidenceRepository.findByEvidenceReference(reference).isPresent()) {
            reference = String.format("EVD-%d-%04d", year, nextVal + suffix);
            suffix++;
        }

        ReviewEvidenceReferenceEntity evidence = ReviewEvidenceReferenceEntity.builder()
                .reviewId(review.getId())
                .reviewReference(review.getReviewReference())
                .evidenceReference(reference)
                .evidenceTitle(request.getEvidenceTitle())
                .evidenceType(request.getEvidenceType() != null ? request.getEvidenceType().toUpperCase() : "LOG_EXTRACT")
                .sourceSystem("INCIDENT_DIAGNOSTICS")
                .sourceIdentifier(request.getUriOrLocation())
                .uriOrLocation(request.getUriOrLocation())
                .fileHashSha256(request.getFileHashSha256())
                .description(request.getEvidenceTitle())
                .confidentialityLevel(request.getConfidentialityLevel() != null ? request.getConfidentialityLevel().toUpperCase() : "INTERNAL")
                .notes(request.getNotes())
                .authorUserId(actorUserId)
                .authorName(actorUserId != null ? actorUserId : "Reviewer")
                .isVerified(false)
                .build();

        ReviewEvidenceReferenceEntity saved = evidenceRepository.save(evidence);

        recordAudit(review.getId(), "EVIDENCE_ATTACHED", "ReviewEvidenceReference", saved.getId(),
                "Attached evidence " + reference + " (" + saved.getEvidenceTitle() + ")",
                null, saved.getEvidenceType(), actorUserId);

        return toEvidenceResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReviewEvidenceReferenceResponse> listEvidence(Long reviewId) {
        return evidenceRepository.findByReviewIdOrderByCreatedAtAsc(reviewId)
                .stream()
                .map(this::toEvidenceResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void removeEvidence(Long reviewId, Long evidenceId, String actorUserId) {
        ReviewEvidenceReferenceEntity evidence = evidenceRepository.findById(evidenceId)
                .orElseThrow(() -> new IllegalArgumentException("Evidence not found with id: " + evidenceId));

        if (!evidence.getReviewId().equals(reviewId)) {
            throw new IllegalArgumentException("Evidence does not belong to review: " + reviewId);
        }

        evidenceRepository.delete(evidence);

        recordAudit(reviewId, "EVIDENCE_REMOVED", "ReviewEvidenceReference", evidenceId,
                "Removed evidence " + evidence.getEvidenceReference(), evidence.getEvidenceType(), null, actorUserId);
    }

    private void recordAudit(Long reviewId, String action, String entityType, Long entityId,
                             String details, String previousState, String newState, String actorUserId) {
        ReviewAuditLogEntity audit = ReviewAuditLogEntity.builder()
                .reviewId(reviewId)
                .reviewReference("PIR-" + reviewId)
                .actionType(action)
                .entityType(entityType)
                .entityId(entityId)
                .description(details)
                .previousState(previousState)
                .newState(newState)
                .actorUserId(actorUserId != null ? actorUserId : "SYSTEM")
                .actorName(actorUserId != null ? actorUserId : "SYSTEM")
                .createdAt(LocalDateTime.now())
                .build();
        auditLogRepository.save(audit);
    }

    private ReviewEvidenceReferenceResponse toEvidenceResponse(ReviewEvidenceReferenceEntity entity) {
        return ReviewEvidenceReferenceResponse.builder()
                .id(entity.getId())
                .reviewId(entity.getReviewId())
                .evidenceReference(entity.getEvidenceReference())
                .evidenceTitle(entity.getEvidenceTitle())
                .evidenceType(entity.getEvidenceType())
                .uriOrLocation(entity.getUriOrLocation())
                .fileHashSha256(entity.getFileHashSha256())
                .confidentialityLevel(entity.getConfidentialityLevel())
                .notes(entity.getNotes())
                .uploadedByUserId(entity.getAuthorUserId())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
