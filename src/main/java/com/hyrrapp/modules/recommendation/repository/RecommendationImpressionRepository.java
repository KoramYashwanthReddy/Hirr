package com.hyrrapp.modules.recommendation.repository;

import com.hyrrapp.modules.recommendation.entity.RecommendationImpression;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface RecommendationImpressionRepository extends JpaRepository<RecommendationImpression, Long> {

    Page<RecommendationImpression> findByUserId(Long userId, Pageable pageable);

    Page<RecommendationImpression> findByUserIdAndCategory(
            Long userId,
            RecommendationCategory category,
            Pageable pageable
    );

    List<RecommendationImpression> findTop100ByUserIdOrderByCreatedAtDesc(Long userId);

    long countByUserId(Long userId);

    long countByTargetIdAndCategory(Long targetId, RecommendationCategory category);

    boolean existsByTrackingId(String trackingId);

    Optional<RecommendationImpression> findByUserIdAndIdempotencyKey(Long userId, String idempotencyKey);

    boolean existsByUserIdAndIdempotencyKey(Long userId, String idempotencyKey);

    @Query("SELECT i.targetId FROM RecommendationImpression i WHERE i.userId = :userId AND i.category = :category AND i.createdAt >= :since")
    List<Long> findRecentTargetIds(
            @Param("userId") Long userId,
            @Param("category") RecommendationCategory category,
            @Param("since") LocalDateTime since
    );

    long countByCreatedAtBetween(LocalDateTime start, LocalDateTime end);

    long countByCategoryAndCreatedAtBetween(RecommendationCategory category, LocalDateTime start, LocalDateTime end);

    List<RecommendationImpression> findByCreatedAtBetween(LocalDateTime start, LocalDateTime end);

    List<RecommendationImpression> findByCategoryAndCreatedAtBetween(RecommendationCategory category, LocalDateTime start, LocalDateTime end);

    @Query("SELECT COUNT(DISTINCT i.userId) FROM RecommendationImpression i WHERE i.createdAt >= :start AND i.createdAt <= :end")
    long countDistinctUsersExposedBetween(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT COUNT(DISTINCT i.userId) FROM RecommendationImpression i WHERE i.category = :category AND i.createdAt >= :start AND i.createdAt <= :end")
    long countDistinctUsersExposedByCategoryBetween(@Param("category") RecommendationCategory category, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT COUNT(DISTINCT i.targetId) FROM RecommendationImpression i WHERE i.category = :category AND i.createdAt >= :start AND i.createdAt <= :end")
    long countDistinctTargetIdsByCategoryBetween(@Param("category") RecommendationCategory category, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @org.springframework.data.jpa.repository.Modifying
    @Query("DELETE FROM RecommendationImpression i WHERE i.createdAt < :cutoff")
    int deleteOldImpressions(@Param("cutoff") LocalDateTime cutoff);
}
