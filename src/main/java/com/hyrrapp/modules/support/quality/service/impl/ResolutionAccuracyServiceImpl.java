package com.hyrrapp.modules.support.quality.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.quality.dto.QualityReviewDto;
import com.hyrrapp.modules.support.quality.dto.RecordResolutionAccuracyRequest;
import com.hyrrapp.modules.support.quality.entity.QualityAuditEventEntity;
import com.hyrrapp.modules.support.quality.entity.QualityReviewEntity;
import com.hyrrapp.modules.support.quality.repository.QualityAuditEventRepository;
import com.hyrrapp.modules.support.quality.repository.QualityReviewRepository;
import com.hyrrapp.modules.support.quality.service.QualityReviewService;
import com.hyrrapp.modules.support.quality.service.ResolutionAccuracyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ResolutionAccuracyServiceImpl implements ResolutionAccuracyService {

    private final QualityReviewRepository reviewRepository;
    private final QualityReviewService reviewService;
    private final QualityAuditEventRepository auditEventRepository;

    @Override
    @Transactional
    public QualityReviewDto recordAccuracy(String reviewId, RecordResolutionAccuracyRequest request, UserPrincipal principal) {
        QualityReviewEntity review = reviewRepository.findByReviewId(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("Quality review not found: " + reviewId));

        String accuracy = request.getResolutionAccuracy().toUpperCase();
        review.setResolutionAccuracy(accuracy);
        if (request.getAccuracyNotes() != null) {
            review.setAccuracyNotes(request.getAccuracyNotes());
        }
        review.setUpdatedAt(LocalDateTime.now());
        reviewRepository.save(review);

        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "Reviewer";

        QualityAuditEventEntity event = QualityAuditEventEntity.builder()
                .eventId("AUD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .entityType("REVIEW")
                .entityId(reviewId)
                .action("ACCURACY_ASSESSED")
                .actorId(actorId)
                .actorName(actorName)
                .actorRole("REVIEWER")
                .detailsJson("Recorded resolution accuracy: " + accuracy + (request.getAccuracyNotes() != null ? " - " + request.getAccuracyNotes() : ""))
                .createdAt(LocalDateTime.now())
                .build();
        auditEventRepository.save(event);

        log.info("Recorded resolution accuracy {} for review {} by user {}", accuracy, reviewId, actorId);
        return reviewService.getReview(reviewId);
    }

    @Override
    @Transactional(readOnly = true)
    public QualityReviewDto getAccuracyAssessment(String reviewId) {
        return reviewService.getReview(reviewId);
    }
}

