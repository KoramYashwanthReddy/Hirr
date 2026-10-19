package com.hyrrapp.modules.recommendation.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.request.RecommendationFeedbackRequest;
import com.hyrrapp.modules.recommendation.entity.RecommendationFeedback;
import com.hyrrapp.modules.recommendation.entity.RecommendationImpression;
import com.hyrrapp.modules.recommendation.entity.UserSavedJob;
import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.repository.RecommendationImpressionRepository;
import com.hyrrapp.modules.recommendation.repository.UserSavedJobRepository;
import com.hyrrapp.modules.recommendation.service.RecommendationPersistenceService;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hyrrapp.modules.recommendation.entity.RecommendationActivity;
import com.hyrrapp.modules.recommendation.enums.RecommendationActivityType;
import com.hyrrapp.modules.recommendation.repository.RecommendationActivityRepository;
import org.springframework.beans.factory.annotation.Autowired;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecommendationPersistenceServiceImpl implements RecommendationPersistenceService {

    private final RecommendationFeedbackRepository feedbackRepository;
    private final RecommendationImpressionRepository impressionRepository;
    private final UserSavedJobRepository savedJobRepository;
    private final JobPostingRepository jobPostingRepository;
    private final CacheInvalidationService cacheInvalidationService;

    @Autowired(required = false)
    private RecommendationActivityRepository activityRepository;

    @Override
    @Transactional
    public RecommendationFeedback recordFeedback(UserPrincipal principal, RecommendationFeedbackRequest request) {
        validateUserNotAdmin(principal);

        if (request == null) {
            throw new IllegalArgumentException("Feedback request payload cannot be null");
        }

        Long userId = principal.getId();
        RecommendationCategory category = request.getCategory();
        Long targetId = request.getTargetId();
        FeedbackType feedbackType = request.getFeedbackType();

        RecommendationFeedback feedback = recordFeedback(
                userId,
                category,
                targetId,
                feedbackType,
                request.getReason(),
                request.getRecommendationTrackingId(),
                null
        );

        // If user explicitly saved a recommended job, synchronize with user_saved_jobs
        if (category == RecommendationCategory.JOBS && feedbackType == FeedbackType.SAVE) {
            saveJobInternal(userId, targetId);
        }

        return feedback;
    }

    @Override
    @Transactional
    public RecommendationFeedback recordFeedback(
            Long userId,
            RecommendationCategory category,
            Long targetId,
            FeedbackType feedbackType,
            String reason,
            String trackingId,
            Long companyId) {

        if (userId == null) {
            throw new IllegalArgumentException("User ID cannot be null");
        }
        if (category == null) {
            throw new IllegalArgumentException("Recommendation category cannot be null");
        }
        if (targetId == null) {
            throw new IllegalArgumentException("Target ID cannot be null");
        }
        if (feedbackType == null) {
            throw new IllegalArgumentException("Feedback type cannot be null");
        }

        Optional<RecommendationFeedback> existing = feedbackRepository
                .findByUserIdAndCategoryAndTargetId(userId, category, targetId);

        RecommendationFeedback feedback;
        boolean isSuppression = feedbackType.isSuppressTarget();
        LocalDateTime now = LocalDateTime.now();
        if (existing.isPresent()) {
            feedback = existing.get();
            feedback.setFeedbackType(feedbackType);
            feedback.setReason(reason);
            feedback.setActive(isSuppression);
            if (isSuppression) {
                feedback.setDismissedAt(now);
            }
            if (trackingId != null) {
                feedback.setTrackingId(trackingId);
            }
            if (companyId != null) {
                feedback.setCompanyId(companyId);
            }
            log.debug("Updated recommendation feedback for user {} on {} #{}: {}", userId, category, targetId, feedbackType);
        } else {
            feedback = RecommendationFeedback.builder()
                    .userId(userId)
                    .category(category)
                    .targetId(targetId)
                    .feedbackType(feedbackType)
                    .reason(reason)
                    .trackingId(trackingId)
                    .companyId(companyId)
                    .active(isSuppression)
                    .dismissedAt(isSuppression ? now : null)
                    .build();
            log.debug("Created recommendation feedback for user {} on {} #{}: {}", userId, category, targetId, feedbackType);
        }

        RecommendationFeedback saved = feedbackRepository.save(feedback);

        if (activityRepository != null) {
            try {
                RecommendationActivityType actType = (feedbackType == FeedbackType.DISMISS
                        || feedbackType == FeedbackType.NOT_RELEVANT
                        || feedbackType == FeedbackType.NOT_INTERESTED)
                        ? RecommendationActivityType.RECOMMENDATION_DISMISSED
                        : RecommendationActivityType.RECOMMENDATION_HELPFUL;
                activityRepository.save(RecommendationActivity.builder()
                        .userId(userId)
                        .activityType(actType)
                        .category(category)
                        .targetId(targetId)
                        .trackingId(trackingId)
                        .sourcePlacement("FEEDBACK_ACTION")
                        .build());
            } catch (Exception e) {
                log.debug("Non-fatal: could not log activity for feedback: {}", e.getMessage());
            }
        }

        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<RecommendationFeedback> getFeedback(Long userId, RecommendationCategory category, Long targetId) {
        if (userId == null || category == null || targetId == null) {
            return Optional.empty();
        }
        return feedbackRepository.findByUserIdAndCategoryAndTargetId(userId, category, targetId);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RecommendationFeedback> getUserFeedbackHistory(
            UserPrincipal principal,
            RecommendationCategory category,
            Pageable pageable) {

        validateUserNotAdmin(principal);
        if (category != null) {
            return feedbackRepository.findByUserIdAndCategory(principal.getId(), category, pageable);
        }
        return feedbackRepository.findByUserId(principal.getId(), pageable);
    }

    @Override
    @Transactional
    public void removeFeedback(UserPrincipal principal, RecommendationCategory category, Long targetId) {
        validateUserNotAdmin(principal);
        if (category == null || targetId == null) {
            return;
        }
        feedbackRepository.deleteByUserIdAndCategoryAndTargetId(principal.getId(), category, targetId);
        log.debug("Removed feedback for user {} on {} #{}", principal.getId(), category, targetId);
    }

    @Override
    @Transactional
    public RecommendationImpression recordImpression(
            Long userId,
            RecommendationCategory category,
            Long targetId,
            String trackingId,
            String sourcePlacement) {

        if (userId == null || category == null || targetId == null) {
            return null;
        }

        RecommendationImpression impression = RecommendationImpression.builder()
                .userId(userId)
                .category(category)
                .targetId(targetId)
                .trackingId(trackingId != null ? trackingId : UUID.randomUUID().toString())
                .sourcePlacement(sourcePlacement != null ? sourcePlacement : "DEFAULT_FEED")
                .build();

        return impressionRepository.save(impression);
    }

    @Override
    @Transactional
    public List<RecommendationImpression> recordBulkImpressions(
            Long userId,
            RecommendationCategory category,
            List<Long> targetIds,
            String trackingIdPrefix,
            String sourcePlacement) {

        if (userId == null || category == null || targetIds == null || targetIds.isEmpty()) {
            return Collections.emptyList();
        }

        String prefix = trackingIdPrefix != null ? trackingIdPrefix : UUID.randomUUID().toString();
        List<RecommendationImpression> impressions = new ArrayList<>(targetIds.size());

        for (int i = 0; i < targetIds.size(); i++) {
            Long targetId = targetIds.get(i);
            if (targetId != null) {
                impressions.add(RecommendationImpression.builder()
                        .userId(userId)
                        .category(category)
                        .targetId(targetId)
                        .trackingId(prefix + "-" + i)
                        .sourcePlacement(sourcePlacement != null ? sourcePlacement : "BULK_FEED")
                        .build());
            }
        }

        return impressionRepository.saveAll(impressions);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RecommendationImpression> getUserImpressions(UserPrincipal principal, Pageable pageable) {
        validateUserNotAdmin(principal);
        return impressionRepository.findByUserId(principal.getId(), pageable);
    }

    @Override
    @Transactional
    public UserSavedJob saveJob(UserPrincipal principal, Long jobId) {
        validateUserNotAdmin(principal);
        if (jobId == null) {
            throw new IllegalArgumentException("Job ID cannot be null");
        }

        // Verify that the job posting exists
        if (!jobPostingRepository.existsById(jobId)) {
            throw new ResourceNotFoundException("Job posting not found with ID: " + jobId);
        }

        return saveJobInternal(principal.getId(), jobId);
    }

    private UserSavedJob saveJobInternal(Long userId, Long jobId) {
        Optional<UserSavedJob> existing = savedJobRepository.findByUserIdAndJobId(userId, jobId);
        if (existing.isPresent()) {
            return existing.get();
        }

        UserSavedJob savedJob = UserSavedJob.builder()
                .userId(userId)
                .jobId(jobId)
                .build();

        UserSavedJob persisted = savedJobRepository.save(savedJob);

        // Increment saved count on JobPosting if present
        jobPostingRepository.findById(jobId).ifPresent(job -> {
            Integer current = job.getSavedCount() != null ? job.getSavedCount() : 0;
            job.setSavedCount(current + 1);
            jobPostingRepository.save(job);
        });

        // Invalidate user dashboard cache
        cacheInvalidationService.invalidateUserDashboard(userId);

        if (activityRepository != null) {
            try {
                activityRepository.save(RecommendationActivity.builder()
                        .userId(userId)
                        .activityType(RecommendationActivityType.JOB_SAVED)
                        .category(RecommendationCategory.JOBS)
                        .targetId(jobId)
                        .sourcePlacement("SAVE_ACTION")
                        .build());
            } catch (Exception e) {
                log.debug("Non-fatal: could not log activity for job save: {}", e.getMessage());
            }
        }

        log.info("User {} successfully saved job #{}", userId, jobId);
        return persisted;
    }

    @Override
    @Transactional
    public void unsaveJob(UserPrincipal principal, Long jobId) {
        validateUserNotAdmin(principal);
        if (jobId == null) {
            return;
        }

        Long userId = principal.getId();
        if (savedJobRepository.existsByUserIdAndJobId(userId, jobId)) {
            savedJobRepository.deleteByUserIdAndJobId(userId, jobId);

            // Decrement saved count on JobPosting if present
            jobPostingRepository.findById(jobId).ifPresent(job -> {
                Integer current = job.getSavedCount() != null ? job.getSavedCount() : 0;
                job.setSavedCount(Math.max(0, current - 1));
                jobPostingRepository.save(job);
            });

            if (activityRepository != null) {
                try {
                    activityRepository.save(RecommendationActivity.builder()
                            .userId(userId)
                            .activityType(RecommendationActivityType.JOB_UNSAVED)
                            .category(RecommendationCategory.JOBS)
                            .targetId(jobId)
                            .sourcePlacement("UNSAVE_ACTION")
                            .build());
                } catch (Exception e) {
                    log.debug("Non-fatal: could not log activity for job unsave: {}", e.getMessage());
                }
            }

            cacheInvalidationService.invalidateUserDashboard(userId);
            log.info("User {} unsaved job #{}", userId, jobId);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isJobSaved(Long userId, Long jobId) {
        if (userId == null || jobId == null) {
            return false;
        }
        return savedJobRepository.existsByUserIdAndJobId(userId, jobId);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<UserSavedJob> getSavedJobs(UserPrincipal principal, Pageable pageable) {
        validateUserNotAdmin(principal);
        return savedJobRepository.findByUserId(principal.getId(), pageable);
    }

    private void validateUserNotAdmin(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required to interact with recommendation persistence");
        }
        if (principal.getRole() == Role.ADMIN || principal.getRole() == Role.SUPER_ADMIN) {
            throw new AccessDeniedException("Administrative accounts (ADMIN / SUPER_ADMIN) are strictly excluded from recommendation interaction feeds");
        }
    }
}
