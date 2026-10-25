package com.hyrrapp.recommendation.service;

import com.hyrrapp.recommendation.dto.RecommendationDismissalRequest;
import com.hyrrapp.recommendation.dto.RecommendationFeedbackRequest;
import com.hyrrapp.recommendation.entity.RecommendationFeedback;
import com.hyrrapp.recommendation.enums.FeedbackType;
import com.hyrrapp.recommendation.enums.RecommendationCategory;
import com.hyrrapp.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.recommendation.security.RecommendationPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecommendationFeedbackServiceImpl implements RecommendationFeedbackService {

    private final RecommendationFeedbackRepository feedbackRepository;

    @Override
    @Transactional
    public RecommendationFeedback submitFeedback(RecommendationPrincipal principal, RecommendationFeedbackRequest request) {
        Long userId = principal.getId();
        Optional<RecommendationFeedback> existing = feedbackRepository.findByUserIdAndCategoryAndTargetId(
                userId, request.getCategory(), request.getTargetId()
        );

        RecommendationFeedback feedback = existing.orElseGet(() -> RecommendationFeedback.builder()
                .userId(userId)
                .category(request.getCategory())
                .targetId(request.getTargetId())
                .build());

        feedback.setFeedbackType(request.getFeedbackType());
        feedback.setReason(request.getReason());
        feedback.setTrackingId(request.getTrackingId());
        feedback.setCompanyId(request.getCompanyId());
        feedback.setActive(true);
        if (request.getFeedbackType() == FeedbackType.DISMISSED) {
            feedback.setDismissedAt(LocalDateTime.now());
        }

        return feedbackRepository.save(feedback);
    }

    @Override
    @Transactional
    public RecommendationFeedback dismissRecommendation(RecommendationPrincipal principal, RecommendationDismissalRequest request) {
        Long userId = principal.getId();
        Optional<RecommendationFeedback> existing = feedbackRepository.findByUserIdAndCategoryAndTargetId(
                userId, request.getCategory(), request.getTargetId()
        );

        RecommendationFeedback feedback = existing.orElseGet(() -> RecommendationFeedback.builder()
                .userId(userId)
                .category(request.getCategory())
                .targetId(request.getTargetId())
                .build());

        feedback.setFeedbackType(FeedbackType.DISMISSED);
        feedback.setReason(request.getReason());
        feedback.setTrackingId(request.getTrackingId());
        feedback.setActive(true);
        feedback.setDismissedAt(LocalDateTime.now());

        return feedbackRepository.save(feedback);
    }

    @Override
    @Transactional
    public RecommendationFeedback restoreDismissal(RecommendationPrincipal principal, RecommendationCategory category, Long targetId) {
        Long userId = principal.getId();
        Optional<RecommendationFeedback> existing = feedbackRepository.findByUserIdAndCategoryAndTargetId(userId, category, targetId);
        if (existing.isPresent()) {
            RecommendationFeedback feedback = existing.get();
            feedback.setActive(false);
            return feedbackRepository.save(feedback);
        }
        return null;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getDismissalStatus(RecommendationPrincipal principal, RecommendationCategory category, Long targetId) {
        Long userId = principal.getId();
        Optional<RecommendationFeedback> existing = feedbackRepository.findByUserIdAndCategoryAndTargetId(userId, category, targetId);
        boolean isDismissed = existing.isPresent() && existing.get().isActive() && existing.get().getFeedbackType() == FeedbackType.DISMISSED;

        return Map.of(
                "userId", userId,
                "category", category,
                "targetId", targetId,
                "isDismissed", isDismissed,
                "feedbackType", existing.map(RecommendationFeedback::getFeedbackType).orElse(null)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Set<Long> getSuppressedTargetIds(Long userId, RecommendationCategory category) {
        return feedbackRepository.findSuppressedTargetIds(userId, category);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RecommendationFeedback> getUserFeedbackHistory(RecommendationPrincipal principal, RecommendationCategory category, Pageable pageable) {
        if (category != null) {
            return feedbackRepository.findByUserIdAndCategoryOrderByCreatedAtDesc(principal.getId(), category, pageable);
        }
        return feedbackRepository.findByUserIdOrderByCreatedAtDesc(principal.getId(), pageable);
    }
}
