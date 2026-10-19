package com.hyrrapp.modules.recommendation.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.request.RecommendationDismissalRequest;
import com.hyrrapp.modules.recommendation.dto.request.RecommendationFeedbackRequest;
import com.hyrrapp.modules.recommendation.dto.response.RecommendationDismissalStatusDto;
import com.hyrrapp.modules.recommendation.entity.RecommendationFeedback;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Set;

/**
 * Service contract for Module 10: Recommendation Feedback, Dismissals & Personalization Controls.
 */
public interface RecommendationFeedbackService {

    /**
     * Records or updates user feedback on a recommendation target with validation, security enforcement, and cache invalidation.
     */
    RecommendationFeedback submitFeedback(UserPrincipal principal, RecommendationFeedbackRequest request);

    /**
     * Explicitly dismisses or hides a recommendation item, suppressing it from future feeds.
     */
    RecommendationFeedback dismissRecommendation(UserPrincipal principal, RecommendationDismissalRequest request);

    /**
     * Restores/undoes a previously dismissed recommendation item.
     */
    RecommendationFeedback restoreDismissal(UserPrincipal principal, RecommendationCategory category, Long targetId);

    /**
     * Checks if a target is actively suppressed for a given user and category (accounting for active status & TTL expiration).
     */
    boolean isSuppressed(Long userId, RecommendationCategory category, Long targetId);

    /**
     * Returns the set of all actively suppressed target IDs for a given user and category, using Redis cache with DB fallback.
     */
    Set<Long> getSuppressedTargetIds(Long userId, RecommendationCategory category);

    /**
     * Retrieves the paginated feedback history for the authenticated user, optionally filtered by category and active status.
     */
    Page<RecommendationFeedback> getUserFeedbackHistory(UserPrincipal principal, RecommendationCategory category, Boolean activeOnly, Pageable pageable);

    /**
     * Retrieves the detailed suppression and dismissal status of a target for the authenticated user.
     */
    RecommendationDismissalStatusDto getDismissalStatus(UserPrincipal principal, RecommendationCategory category, Long targetId);

    /**
     * Removes/deletes feedback record for target, restoring default recommendation behavior.
     */
    void removeFeedback(UserPrincipal principal, RecommendationCategory category, Long targetId);
}
