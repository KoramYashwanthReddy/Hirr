package com.hyrrapp.modules.recommendation.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.response.RecommendationHistoryDto;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Service contract managing persistent recommendation history recording, bounded retrieval,
 * and retention lifecycle.
 */
public interface RecommendationHistoryService {

    /**
     * Entry record for bulk recommendation history persistence.
     */
    record HistoryItem(Long targetId, Double matchScore) {}

    /**
     * Records a single recommendation delivery in the history store.
     */
    void recordHistory(
            Long userId,
            RecommendationCategory category,
            Long targetId,
            Double matchScore,
            String algorithmVersion,
            String trackingId,
            Long companyId,
            int retentionDays
    );

    /**
     * Efficiently records multiple generated recommendations in bulk.
     */
    void recordBulkHistory(
            Long userId,
            RecommendationCategory category,
            List<HistoryItem> items,
            String algorithmVersion,
            String trackingId,
            Long companyId,
            int retentionDays
    );

    /**
     * Retrieves paginated history for the authenticated user, optionally filtered by category.
     */
    Page<RecommendationHistoryDto> getUserHistory(
            UserPrincipal principal,
            RecommendationCategory category,
            Pageable pageable
    );

    /**
     * Purges expired recommendation history past the given cutoff date.
     * Returns count of records deleted.
     */
    int purgeExpiredHistory(LocalDateTime cutoff);
}
