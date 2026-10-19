package com.hyrrapp.modules.recommendation.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.request.ActivityRecordRequest;
import com.hyrrapp.modules.recommendation.dto.request.BatchActivityRequest;
import com.hyrrapp.modules.recommendation.dto.request.BatchImpressionRequest;
import com.hyrrapp.modules.recommendation.dto.request.ImpressionRecordRequest;
import com.hyrrapp.modules.recommendation.dto.response.RecommendationActivityDto;
import com.hyrrapp.modules.recommendation.entity.RecommendationImpression;
import org.springframework.data.domain.Pageable;

import java.util.List;

/**
 * Service contract for capturing and persisting recommendation impressions,
 * user interactions, and engagement signals.
 */
public interface RecommendationTrackingService {

    /**
     * Records a single recommendation impression.
     * Prevents duplicate writes when a matching idempotency key is supplied.
     */
    RecommendationImpression recordImpression(UserPrincipal principal, ImpressionRecordRequest request);

    /**
     * Records a batch of recommendation impressions with deduplication and bounded batch sizing.
     */
    List<RecommendationImpression> recordBatchImpressions(UserPrincipal principal, BatchImpressionRequest batchRequest);

    /**
     * Records an interactive engagement event (click, view, feedback, business action).
     */
    RecommendationActivityDto recordActivity(UserPrincipal principal, ActivityRecordRequest request);

    /**
     * Records a batch of interactive engagement events.
     */
    List<RecommendationActivityDto> recordBatchActivities(UserPrincipal principal, BatchActivityRequest batchRequest);

    /**
     * Retrieves a bounded paginated list of the authenticated user's recent recommendation activities.
     */
    PageResponse<RecommendationActivityDto> getUserActivities(UserPrincipal principal, Pageable pageable);
}
