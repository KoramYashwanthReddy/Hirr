package com.hyrrapp.modules.recommendation.repository;

import com.hyrrapp.modules.recommendation.entity.RecommendationHistory;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Spring Data JPA repository for recommendation history and audit trails.
 */
@Repository
public interface RecommendationHistoryRepository extends JpaRepository<RecommendationHistory, Long> {

    Page<RecommendationHistory> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    Page<RecommendationHistory> findByUserIdAndCategoryOrderByCreatedAtDesc(
            Long userId,
            RecommendationCategory category,
            Pageable pageable
    );

    List<RecommendationHistory> findByUserIdAndTrackingId(Long userId, String trackingId);

    @Modifying
    @Query("DELETE FROM RecommendationHistory h WHERE h.expiresAt < :cutoff")
    int deleteExpiredHistory(@Param("cutoff") LocalDateTime cutoff);

    long countByUserId(Long userId);

    long countByUserIdAndCategory(Long userId, RecommendationCategory category);
}
