package com.hyrrapp.modules.recommendation.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.request.RecommendationDismissalRequest;
import com.hyrrapp.modules.recommendation.dto.request.RecommendationFeedbackRequest;
import com.hyrrapp.modules.recommendation.dto.response.RecommendationDismissalStatusDto;
import com.hyrrapp.modules.recommendation.entity.RecommendationFeedback;
import com.hyrrapp.modules.recommendation.entity.UserSavedJob;
import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.event.RecommendationFeedbackEvent;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.repository.UserSavedJobRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.RecommendationFeedbackService;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Production implementation of Module 10: Recommendation Feedback, Dismissals & Personalization Controls.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RecommendationFeedbackServiceImpl implements RecommendationFeedbackService {

    private final RecommendationFeedbackRepository feedbackRepository;
    private final JobPostingRepository jobPostingRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final UserSavedJobRepository savedJobRepository;
    private final RecommendationSecurityValidator securityValidator;
    private final RedisKeyService redisKeyService;
    private final ObjectProvider<CacheService> cacheServiceProvider;
    private final ObjectProvider<CacheInvalidationService> cacheInvalidationServiceProvider;
    private final ApplicationEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;

    private static final long SUPPRESSED_CACHE_TTL_SECONDS = 3600; // 1 hour

    private static final Set<FeedbackType> SUPPRESSION_FEEDBACK_TYPES = Arrays.stream(FeedbackType.values())
            .filter(FeedbackType::isSuppressTarget)
            .collect(Collectors.toSet());

    @Override
    @Transactional
    public RecommendationFeedback submitFeedback(UserPrincipal principal, RecommendationFeedbackRequest request) {
        securityValidator.assertUserNotAdmin(principal);

        if (request == null) {
            throw new IllegalArgumentException("Feedback request payload cannot be null");
        }

        Long userId = principal.getId();
        RecommendationCategory category = request.getCategory();
        Long targetId = request.getTargetId();
        FeedbackType feedbackType = request.getFeedbackType();

        validateTarget(category, targetId);

        // Check if job application exists when user specifies ALREADY_APPLIED
        if (category == RecommendationCategory.JOBS && feedbackType == FeedbackType.ALREADY_APPLIED) {
            boolean hasApplication = jobApplicationRepository.existsByIdAndUserId(targetId, userId);
            log.info("User #{} submitted ALREADY_APPLIED feedback on job #{}. Authoritative application exists: {}",
                    userId, targetId, hasApplication);
        }

        Optional<RecommendationFeedback> existingOpt = feedbackRepository
                .findByUserIdAndCategoryAndTargetId(userId, category, targetId);

        boolean isSuppression = feedbackType.isSuppressTarget();
        LocalDateTime now = LocalDateTime.now();

        RecommendationFeedback feedback;
        if (existingOpt.isPresent()) {
            feedback = existingOpt.get();

            // Idempotent check: if unchanged, return without rewriting
            if (feedback.getFeedbackType() == feedbackType
                    && feedback.isActive() == isSuppression
                    && Objects.equals(feedback.getReason(), request.getReason())) {
                log.debug("Idempotent feedback received from user #{} on {} #{}; skipping redundant update",
                        userId, category, targetId);
                return feedback;
            }

            feedback.setFeedbackType(feedbackType);
            feedback.setReason(request.getReason());
            feedback.setTrackingId(request.getRecommendationTrackingId());
            feedback.setActive(isSuppression);
            if (isSuppression) {
                feedback.setDismissedAt(now);
                feedback.setExpiresAt(null); // indefinite unless requested via dismissal API
            } else {
                feedback.setDismissedAt(null);
                feedback.setExpiresAt(null);
            }
        } else {
            feedback = RecommendationFeedback.builder()
                    .userId(userId)
                    .category(category)
                    .targetId(targetId)
                    .feedbackType(feedbackType)
                    .reason(request.getReason())
                    .trackingId(request.getRecommendationTrackingId())
                    .active(isSuppression)
                    .dismissedAt(isSuppression ? now : null)
                    .expiresAt(null)
                    .build();
        }

        // Synchronize saved jobs if explicit SAVE action
        if (category == RecommendationCategory.JOBS && feedbackType == FeedbackType.SAVE) {
            saveJobInternal(userId, targetId);
        }

        RecommendationFeedback saved = feedbackRepository.save(feedback);

        // Cache eviction
        evictSuppressionCache(userId, category);

        // Application event dispatch
        publishEvent(userId, category, targetId, feedbackType, saved.isActive(), request.getReason(), request.getRecommendationTrackingId());

        log.info("Recorded feedback {} for user #{} on {} #{}", feedbackType, userId, category, targetId);
        return saved;
    }

    @Override
    @Transactional
    public RecommendationFeedback dismissRecommendation(UserPrincipal principal, RecommendationDismissalRequest request) {
        securityValidator.assertUserNotAdmin(principal);

        if (request == null) {
            throw new IllegalArgumentException("Dismissal request cannot be null");
        }

        Long userId = principal.getId();
        RecommendationCategory category = request.getCategory();
        Long targetId = request.getTargetId();
        FeedbackType feedbackType = request.getFeedbackType() != null ? request.getFeedbackType() : FeedbackType.DISMISS;

        validateTarget(category, targetId);

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expiresAt = request.getDurationDays() != null && request.getDurationDays() > 0
                ? now.plusDays(request.getDurationDays())
                : null;

        Optional<RecommendationFeedback> existingOpt = feedbackRepository
                .findByUserIdAndCategoryAndTargetId(userId, category, targetId);

        RecommendationFeedback feedback;
        if (existingOpt.isPresent()) {
            feedback = existingOpt.get();
            feedback.setFeedbackType(feedbackType);
            feedback.setReason(request.getReason());
            feedback.setTrackingId(request.getTrackingId());
            feedback.setActive(true);
            feedback.setDismissedAt(now);
            feedback.setExpiresAt(expiresAt);
        } else {
            feedback = RecommendationFeedback.builder()
                    .userId(userId)
                    .category(category)
                    .targetId(targetId)
                    .feedbackType(feedbackType)
                    .reason(request.getReason())
                    .trackingId(request.getTrackingId())
                    .active(true)
                    .dismissedAt(now)
                    .expiresAt(expiresAt)
                    .build();
        }

        RecommendationFeedback saved = feedbackRepository.save(feedback);

        evictSuppressionCache(userId, category);
        publishEvent(userId, category, targetId, feedbackType, true, request.getReason(), request.getTrackingId());

        log.info("Dismissed recommendation for user #{} on {} #{}, expiresAt: {}", userId, category, targetId, expiresAt);
        return saved;
    }

    @Override
    @Transactional
    public RecommendationFeedback restoreDismissal(UserPrincipal principal, RecommendationCategory category, Long targetId) {
        securityValidator.assertUserNotAdmin(principal);

        if (category == null || targetId == null) {
            throw new IllegalArgumentException("Category and targetId must not be null");
        }

        Long userId = principal.getId();
        Optional<RecommendationFeedback> existingOpt = feedbackRepository
                .findByUserIdAndCategoryAndTargetId(userId, category, targetId);

        if (existingOpt.isEmpty()) {
            log.debug("No feedback record found to restore for user #{} on {} #{}", userId, category, targetId);
            return null;
        }

        RecommendationFeedback feedback = existingOpt.get();
        if (!feedback.isActive()) {
            log.debug("Recommendation is already active/restored for user #{} on {} #{}", userId, category, targetId);
            return feedback;
        }

        feedback.setActive(false);
        feedback.setDismissedAt(null);
        feedback.setExpiresAt(null);

        RecommendationFeedback saved = feedbackRepository.save(feedback);

        evictSuppressionCache(userId, category);
        publishEvent(userId, category, targetId, feedback.getFeedbackType(), false, "RESTORED", feedback.getTrackingId());

        log.info("Restored recommendation dismissal for user #{} on {} #{}", userId, category, targetId);
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isSuppressed(Long userId, RecommendationCategory category, Long targetId) {
        if (userId == null || category == null || targetId == null) {
            return false;
        }

        Set<Long> suppressedIds = getSuppressedTargetIds(userId, category);
        return suppressedIds.contains(targetId);
    }

    @Override
    @Transactional(readOnly = true)
    public Set<Long> getSuppressedTargetIds(Long userId, RecommendationCategory category) {
        if (userId == null || category == null) {
            return Collections.emptySet();
        }

        CacheService cacheService = cacheServiceProvider.getIfAvailable();
        String cacheKey = redisKeyService.getRecommendationSuppressedKey(userId, category.name());

        // 1. Try Redis cache
        if (cacheService != null) {
            try {
                Optional<String> cachedJson = cacheService.getString(cacheKey);
                if (cachedJson.isPresent() && !cachedJson.get().isBlank()) {
                    List<Long> cachedList = objectMapper.readValue(cachedJson.get(), new TypeReference<List<Long>>() {});
                    return new HashSet<>(cachedList);
                }
            } catch (Exception ex) {
                log.debug("Non-fatal: could not deserialize suppressed recommendation cache: {}", ex.getMessage());
            }
        }

        // 2. Fallback to database
        LocalDateTime now = LocalDateTime.now();
        List<Long> dbSuppressed = feedbackRepository.findActiveSuppressedTargetIds(
                userId,
                category,
                SUPPRESSION_FEEDBACK_TYPES,
                now
        );
        Set<Long> result = new HashSet<>(dbSuppressed);

        // 3. Populate Redis cache
        if (cacheService != null) {
            try {
                String json = objectMapper.writeValueAsString(new ArrayList<>(result));
                cacheService.setString(cacheKey, json, SUPPRESSED_CACHE_TTL_SECONDS);
            } catch (Exception ex) {
                log.debug("Non-fatal: could not serialize suppressed recommendation cache: {}", ex.getMessage());
            }
        }

        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RecommendationFeedback> getUserFeedbackHistory(
            UserPrincipal principal,
            RecommendationCategory category,
            Boolean activeOnly,
            Pageable pageable) {

        securityValidator.assertUserNotAdmin(principal);
        Long userId = principal.getId();

        if (activeOnly != null) {
            if (category != null) {
                return feedbackRepository.findByUserIdAndCategoryAndActive(userId, category, activeOnly, pageable);
            }
            return feedbackRepository.findByUserIdAndActive(userId, activeOnly, pageable);
        }

        if (category != null) {
            return feedbackRepository.findByUserIdAndCategory(userId, category, pageable);
        }
        return feedbackRepository.findByUserId(userId, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public RecommendationDismissalStatusDto getDismissalStatus(
            UserPrincipal principal,
            RecommendationCategory category,
            Long targetId) {

        securityValidator.assertUserNotAdmin(principal);
        Long userId = principal.getId();

        Optional<RecommendationFeedback> feedbackOpt = feedbackRepository
                .findByUserIdAndCategoryAndTargetId(userId, category, targetId);

        if (feedbackOpt.isEmpty()) {
            return RecommendationDismissalStatusDto.builder()
                    .category(category)
                    .targetId(targetId)
                    .suppressed(false)
                    .active(false)
                    .feedbackType(null)
                    .reason(null)
                    .dismissedAt(null)
                    .expiresAt(null)
                    .expired(false)
                    .build();
        }

        RecommendationFeedback feedback = feedbackOpt.get();
        boolean isExpired = feedback.getExpiresAt() != null && feedback.getExpiresAt().isBefore(LocalDateTime.now());
        boolean isSuppressed = feedback.isActive() && feedback.getFeedbackType().isSuppressTarget() && !isExpired;

        return RecommendationDismissalStatusDto.builder()
                .category(category)
                .targetId(targetId)
                .suppressed(isSuppressed)
                .active(feedback.isActive())
                .feedbackType(feedback.getFeedbackType())
                .reason(feedback.getReason())
                .dismissedAt(feedback.getDismissedAt())
                .expiresAt(feedback.getExpiresAt())
                .expired(isExpired)
                .build();
    }

    @Override
    @Transactional
    public void removeFeedback(UserPrincipal principal, RecommendationCategory category, Long targetId) {
        securityValidator.assertUserNotAdmin(principal);

        if (category == null || targetId == null) {
            throw new IllegalArgumentException("Category and targetId must not be null");
        }

        Long userId = principal.getId();
        feedbackRepository.deleteByUserIdAndCategoryAndTargetId(userId, category, targetId);
        evictSuppressionCache(userId, category);
        log.info("Completely removed feedback for user #{} on {} #{}", userId, category, targetId);
    }

    private void validateTarget(RecommendationCategory category, Long targetId) {
        if (category == null) {
            throw new IllegalArgumentException("Recommendation category cannot be null");
        }
        if (targetId == null || targetId <= 0) {
            throw new IllegalArgumentException("Target identifier must be a positive integer");
        }

        if (category == RecommendationCategory.JOBS) {
            if (!jobPostingRepository.existsById(targetId)) {
                throw new ResourceNotFoundException("Job posting not found with ID: " + targetId);
            }
        }
    }

    private void saveJobInternal(Long userId, Long jobId) {
        if (!savedJobRepository.existsByUserIdAndJobId(userId, jobId)) {
            UserSavedJob savedJob = UserSavedJob.builder()
                    .userId(userId)
                    .jobId(jobId)
                    .build();
            savedJobRepository.save(savedJob);
            log.info("User #{} saved recommended job #{}", userId, jobId);
        }
    }

    private void evictSuppressionCache(Long userId, RecommendationCategory category) {
        CacheService cacheService = cacheServiceProvider.getIfAvailable();
        if (cacheService != null && userId != null) {
            cacheService.delete(redisKeyService.getRecommendationSuppressedKey(userId, category.name()));
        }

        CacheInvalidationService invalidationService = cacheInvalidationServiceProvider.getIfAvailable();
        if (invalidationService != null && userId != null) {
            invalidationService.invalidateRecommendationFeedback(userId, category.name());
        }
    }

    private void publishEvent(Long userId, RecommendationCategory category, Long targetId,
                              FeedbackType feedbackType, boolean active, String reason, String trackingId) {
        try {
            RecommendationFeedbackEvent event = RecommendationFeedbackEvent.builder()
                    .userId(userId)
                    .category(category)
                    .targetId(targetId)
                    .feedbackType(feedbackType)
                    .active(active)
                    .reason(reason)
                    .trackingId(trackingId)
                    .timestamp(LocalDateTime.now())
                    .build();
            eventPublisher.publishEvent(event);
        } catch (Exception ex) {
            log.debug("Non-fatal: could not publish RecommendationFeedbackEvent: {}", ex.getMessage());
        }
    }
}
