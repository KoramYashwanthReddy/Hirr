package com.hyrrapp.modules.recommendation.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.request.RecommendationFeedbackRequest;
import com.hyrrapp.modules.recommendation.entity.RecommendationFeedback;
import com.hyrrapp.modules.recommendation.entity.RecommendationImpression;
import com.hyrrapp.modules.recommendation.entity.UserSavedJob;
import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

/**
 * Service contract governing recommendation feedback, impression tracking,
 * and user saved-job persistence with security context derivation.
 */
public interface RecommendationPersistenceService {

    /**
     * Records or updates recommendation feedback submitted by the authenticated user.
     */
    RecommendationFeedback recordFeedback(UserPrincipal principal, RecommendationFeedbackRequest request);

    /**
     * Programmatic feedback persistence for internal workflows.
     */
    RecommendationFeedback recordFeedback(
            Long userId,
            RecommendationCategory category,
            Long targetId,
            FeedbackType feedbackType,
            String reason,
            String trackingId,
            Long companyId
    );

    /**
     * Retrieves current feedback state for a user and recommendation target.
     */
    Optional<RecommendationFeedback> getFeedback(Long userId, RecommendationCategory category, Long targetId);

    /**
     * Retrieves paginated feedback history for the authenticated user.
     */
    Page<RecommendationFeedback> getUserFeedbackHistory(
            UserPrincipal principal,
            RecommendationCategory category,
            Pageable pageable
    );

    /**
     * Removes active feedback for a given target.
     */
    void removeFeedback(UserPrincipal principal, RecommendationCategory category, Long targetId);

    /**
     * Records an impression event when a recommendation is delivered or rendered.
     */
    RecommendationImpression recordImpression(
            Long userId,
            RecommendationCategory category,
            Long targetId,
            String trackingId,
            String sourcePlacement
    );

    /**
     * Records multiple recommendation impressions efficiently in bulk.
     */
    List<RecommendationImpression> recordBulkImpressions(
            Long userId,
            RecommendationCategory category,
            List<Long> targetIds,
            String trackingIdPrefix,
            String sourcePlacement
    );

    /**
     * Retrieves recent impressions for the authenticated user.
     */
    Page<RecommendationImpression> getUserImpressions(UserPrincipal principal, Pageable pageable);

    /**
     * Saves / bookmarks a job for the authenticated user.
     */
    UserSavedJob saveJob(UserPrincipal principal, Long jobId);

    /**
     * Unsaves / removes a bookmark for the authenticated user.
     */
    void unsaveJob(UserPrincipal principal, Long jobId);

    /**
     * Checks if a specific job is saved by the user.
     */
    boolean isJobSaved(Long userId, Long jobId);

    /**
     * Retrieves paginated saved jobs for the authenticated user.
     */
    Page<UserSavedJob> getSavedJobs(UserPrincipal principal, Pageable pageable);
}
