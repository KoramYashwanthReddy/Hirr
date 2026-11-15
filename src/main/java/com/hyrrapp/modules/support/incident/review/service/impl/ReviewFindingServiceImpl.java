package com.hyrrapp.modules.support.incident.review.service.impl;

import com.hyrrapp.modules.support.incident.review.dto.CreateReviewFindingRequest;
import com.hyrrapp.modules.support.incident.review.dto.ReviewFindingResponse;
import com.hyrrapp.modules.support.incident.review.dto.UpdateReviewFindingRequest;
import com.hyrrapp.modules.support.incident.review.entity.PostIncidentReviewEntity;
import com.hyrrapp.modules.support.incident.review.entity.ReviewAuditLogEntity;
import com.hyrrapp.modules.support.incident.review.entity.ReviewFindingEntity;
import com.hyrrapp.modules.support.incident.review.repository.CorrectivePreventiveActionRepository;
import com.hyrrapp.modules.support.incident.review.repository.PostIncidentReviewRepository;
import com.hyrrapp.modules.support.incident.review.repository.ReviewAuditLogRepository;
import com.hyrrapp.modules.support.incident.review.repository.ReviewFindingRepository;
import com.hyrrapp.modules.support.incident.review.service.ReviewFindingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.Year;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReviewFindingServiceImpl implements ReviewFindingService {

    private final ReviewFindingRepository findingRepository;
    private final PostIncidentReviewRepository reviewRepository;
    private final CorrectivePreventiveActionRepository actionRepository;
    private final ReviewAuditLogRepository auditLogRepository;

    @Override
    @Transactional
    public ReviewFindingResponse createFinding(Long reviewId, CreateReviewFindingRequest request, String actorUserId) {
        PostIncidentReviewEntity review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("Post-Incident Review not found with id: " + reviewId));

        int year = Year.now().getValue();
        long nextVal = findingRepository.count() + 1;
        String reference = String.format("FND-%d-%04d", year, nextVal);

        int suffix = 1;
        while (findingRepository.findByFindingReference(reference).isPresent()) {
            reference = String.format("FND-%d-%04d", year, nextVal + suffix);
            suffix++;
        }

        boolean isPrimary = Boolean.TRUE.equals(request.getIsPrimaryRootCause());
        if (isPrimary) {
            // Unset existing primary root cause for this review
            findingRepository.findByReviewIdOrderBySequenceOrderAsc(reviewId)
                    .stream()
                    .filter(f -> Boolean.TRUE.equals(f.getIsPrimaryRootCause()))
                    .forEach(f -> {
                        f.setIsPrimaryRootCause(false);
                        findingRepository.save(f);
                    });
        }

        int sequence = (request.getSequenceOrder() != null) ? request.getSequenceOrder() :
                findingRepository.findByReviewIdOrderBySequenceOrderAsc(reviewId).size() + 1;

        ReviewFindingEntity finding = ReviewFindingEntity.builder()
                .reviewId(review.getId())
                .reviewReference(review.getReviewReference())
                .findingReference(reference)
                .title(request.getDescription())
                .findingType(request.getFindingType() != null ? request.getFindingType().toUpperCase() : "ROOT_CAUSE")
                .category(request.getCategory() != null ? request.getCategory().toUpperCase() : "UNKNOWN")
                .description(request.getDescription())
                .detailedExplanation(request.getDetailedExplanation())
                .sequenceOrder(sequence)
                .confidenceLevel(request.getConfidenceLevel() != null ? request.getConfidenceLevel().toUpperCase() : "CONFIRMED")
                .isPrimaryRootCause(isPrimary)
                .evidenceSummary(request.getEvidenceSummary())
                .identifiedByUserId(actorUserId != null ? actorUserId : "SYSTEM")
                .identifiedByName(actorUserId != null ? actorUserId : "Reviewer")
                .build();

        ReviewFindingEntity saved = findingRepository.save(finding);

        recordAudit(review.getId(), "FINDING_CREATED", "ReviewFinding", saved.getId(),
                "Created finding " + reference + " (" + saved.getFindingType() + " / " + saved.getCategory() + ")",
                null, saved.getFindingType(), actorUserId);

        return toFindingResponse(saved);
    }

    @Override
    @Transactional
    public ReviewFindingResponse updateFinding(Long reviewId, Long findingId, UpdateReviewFindingRequest request, String actorUserId) {
        ReviewFindingEntity finding = findingRepository.findById(findingId)
                .orElseThrow(() -> new IllegalArgumentException("Finding not found with id: " + findingId));

        if (!finding.getReviewId().equals(reviewId)) {
            throw new IllegalArgumentException("Finding does not belong to review id: " + reviewId);
        }

        if (Boolean.TRUE.equals(request.getIsPrimaryRootCause()) && !Boolean.TRUE.equals(finding.getIsPrimaryRootCause())) {
            // Unset existing primary root cause
            findingRepository.findByReviewIdOrderBySequenceOrderAsc(reviewId)
                    .stream()
                    .filter(f -> Boolean.TRUE.equals(f.getIsPrimaryRootCause()) && !f.getId().equals(findingId))
                    .forEach(f -> {
                        f.setIsPrimaryRootCause(false);
                        findingRepository.save(f);
                    });
            finding.setIsPrimaryRootCause(true);
        } else if (request.getIsPrimaryRootCause() != null) {
            finding.setIsPrimaryRootCause(request.getIsPrimaryRootCause());
        }

        if (request.getFindingType() != null) finding.setFindingType(request.getFindingType().toUpperCase());
        if (request.getCategory() != null) finding.setCategory(request.getCategory().toUpperCase());
        if (request.getDescription() != null) finding.setDescription(request.getDescription());
        if (request.getDetailedExplanation() != null) finding.setDetailedExplanation(request.getDetailedExplanation());
        if (request.getSequenceOrder() != null) finding.setSequenceOrder(request.getSequenceOrder());
        if (request.getConfidenceLevel() != null) finding.setConfidenceLevel(request.getConfidenceLevel().toUpperCase());
        if (request.getEvidenceSummary() != null) finding.setEvidenceSummary(request.getEvidenceSummary());

        ReviewFindingEntity saved = findingRepository.save(finding);

        recordAudit(reviewId, "FINDING_UPDATED", "ReviewFinding", saved.getId(),
                "Updated finding " + saved.getFindingReference(), null, saved.getFindingType(), actorUserId);

        return toFindingResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ReviewFindingResponse getFindingById(Long reviewId, Long findingId) {
        ReviewFindingEntity finding = findingRepository.findById(findingId)
                .orElseThrow(() -> new IllegalArgumentException("Finding not found with id: " + findingId));
        if (!finding.getReviewId().equals(reviewId)) {
            throw new IllegalArgumentException("Finding does not belong to review: " + reviewId);
        }
        return toFindingResponse(finding);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReviewFindingResponse> listFindings(Long reviewId) {
        return findingRepository.findByReviewIdOrderBySequenceOrderAsc(reviewId)
                .stream()
                .map(this::toFindingResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void deleteFinding(Long reviewId, Long findingId, String actorUserId) {
        ReviewFindingEntity finding = findingRepository.findById(findingId)
                .orElseThrow(() -> new IllegalArgumentException("Finding not found with id: " + findingId));
        if (!finding.getReviewId().equals(reviewId)) {
            throw new IllegalArgumentException("Finding does not belong to review: " + reviewId);
        }

        // Dissociate actions pointing to this finding
        actionRepository.findByFindingId(findingId).forEach(act -> {
            act.setFindingId(null);
            actionRepository.save(act);
        });

        findingRepository.delete(finding);

        recordAudit(reviewId, "FINDING_DELETED", "ReviewFinding", findingId,
                "Deleted finding " + finding.getFindingReference(), finding.getFindingType(), null, actorUserId);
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

    private ReviewFindingResponse toFindingResponse(ReviewFindingEntity entity) {
        int actionCount = actionRepository.findByFindingId(entity.getId()).size();
        return ReviewFindingResponse.builder()
                .id(entity.getId())
                .reviewId(entity.getReviewId())
                .findingReference(entity.getFindingReference())
                .findingType(entity.getFindingType())
                .category(entity.getCategory())
                .description(entity.getDescription())
                .detailedExplanation(entity.getDetailedExplanation())
                .sequenceOrder(entity.getSequenceOrder())
                .confidenceLevel(entity.getConfidenceLevel())
                .isPrimaryRootCause(entity.getIsPrimaryRootCause())
                .evidenceSummary(entity.getEvidenceSummary())
                .associatedActionCount(actionCount)
                .createdByUserId(entity.getCreatedByUserId())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

