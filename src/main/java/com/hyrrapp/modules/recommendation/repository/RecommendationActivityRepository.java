package com.hyrrapp.modules.recommendation.repository;

import com.hyrrapp.modules.recommendation.entity.RecommendationActivity;
import com.hyrrapp.modules.recommendation.enums.RecommendationActivityType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface RecommendationActivityRepository extends JpaRepository<RecommendationActivity, Long> {

    Page<RecommendationActivity> findByUserId(Long userId, Pageable pageable);

    Page<RecommendationActivity> findByUserIdAndCategory(
            Long userId,
            RecommendationCategory category,
            Pageable pageable
    );

    Optional<RecommendationActivity> findByUserIdAndIdempotencyKey(Long userId, String idempotencyKey);

    boolean existsByUserIdAndIdempotencyKey(Long userId, String idempotencyKey);

    List<RecommendationActivity> findTop50ByUserIdOrderByCreatedAtDesc(Long userId);

    List<RecommendationActivity> findByUserIdAndCreatedAtAfter(Long userId, LocalDateTime since);

    @Query("SELECT DISTINCT a.targetId FROM RecommendationActivity a " +
           "WHERE a.userId = :userId AND a.category = :category " +
           "AND a.activityType IN :types AND a.createdAt >= :since")
    List<Long> findDistinctTargetIds(
            @Param("userId") Long userId,
            @Param("category") RecommendationCategory category,
            @Param("types") Collection<RecommendationActivityType> types,
            @Param("since") LocalDateTime since
    );

    @Query("SELECT a.category, COUNT(a.id) FROM RecommendationActivity a " +
           "WHERE a.userId = :userId AND a.createdAt >= :since " +
           "GROUP BY a.category")
    List<Object[]> countActivitiesGroupedByCategory(
            @Param("userId") Long userId,
            @Param("since") LocalDateTime since
    );

    long countByUserId(Long userId);

    long countByUserIdAndActivityType(Long userId, RecommendationActivityType activityType);

    long countByActivityTypeInAndCreatedAtBetween(Collection<RecommendationActivityType> types, LocalDateTime start, LocalDateTime end);

    long countByCategoryAndActivityTypeInAndCreatedAtBetween(RecommendationCategory category, Collection<RecommendationActivityType> types, LocalDateTime start, LocalDateTime end);

    List<RecommendationActivity> findByCreatedAtBetween(LocalDateTime start, LocalDateTime end);

    List<RecommendationActivity> findByCategoryAndCreatedAtBetween(RecommendationCategory category, LocalDateTime start, LocalDateTime end);

    @Query("SELECT a.activityType, COUNT(a.id) FROM RecommendationActivity a WHERE a.createdAt >= :start AND a.createdAt <= :end GROUP BY a.activityType")
    List<Object[]> countGroupedByActivityTypeBetween(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT a.category, COUNT(a.id) FROM RecommendationActivity a WHERE a.activityType IN :types AND a.createdAt >= :start AND a.createdAt <= :end GROUP BY a.category")
    List<Object[]> countGroupedByCategoryAndTypesBetween(@Param("types") Collection<RecommendationActivityType> types, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Modifying
    @Query("DELETE FROM RecommendationActivity a WHERE a.createdAt < :cutoff")
    int deleteOldActivities(@Param("cutoff") LocalDateTime cutoff);
}
