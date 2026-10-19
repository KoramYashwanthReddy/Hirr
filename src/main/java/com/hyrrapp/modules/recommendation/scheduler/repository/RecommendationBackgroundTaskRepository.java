package com.hyrrapp.modules.recommendation.scheduler.repository;

import com.hyrrapp.modules.recommendation.scheduler.entity.RecommendationBackgroundTask;
import com.hyrrapp.modules.recommendation.scheduler.enums.RecommendationTaskStatus;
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
public interface RecommendationBackgroundTaskRepository extends JpaRepository<RecommendationBackgroundTask, Long> {

    Optional<RecommendationBackgroundTask> findByTaskId(String taskId);

    Optional<RecommendationBackgroundTask> findByIdempotencyKey(String idempotencyKey);

    @Query("SELECT t FROM RecommendationBackgroundTask t " +
            "WHERE t.status IN :statuses " +
            "AND t.scheduledAt <= :now " +
            "ORDER BY t.priority ASC, t.scheduledAt ASC")
    List<RecommendationBackgroundTask> findClaimableTasks(
            @Param("statuses") Collection<RecommendationTaskStatus> statuses,
            @Param("now") LocalDateTime now,
            Pageable pageable
    );

    @Query("SELECT t FROM RecommendationBackgroundTask t " +
            "WHERE t.status = 'RUNNING' " +
            "AND t.leaseExpiresAt IS NOT NULL " +
            "AND t.leaseExpiresAt <= :now")
    List<RecommendationBackgroundTask> findExpiredLeases(@Param("now") LocalDateTime now);

    long countByStatus(RecommendationTaskStatus status);

    @Query("SELECT t FROM RecommendationBackgroundTask t " +
            "WHERE t.userId = :userId " +
            "ORDER BY t.createdAt DESC")
    List<RecommendationBackgroundTask> findRecentByUserId(@Param("userId") Long userId, Pageable pageable);

    @Query("SELECT t FROM RecommendationBackgroundTask t " +
            "WHERE t.status = 'FAILED' " +
            "ORDER BY t.updatedAt DESC")
    List<RecommendationBackgroundTask> findRecentFailed(Pageable pageable);

    @Modifying
    @Query("DELETE FROM RecommendationBackgroundTask t " +
            "WHERE t.status IN :statuses " +
            "AND t.completedAt IS NOT NULL " +
            "AND t.completedAt < :threshold")
    int deleteOldTasks(
            @Param("statuses") Collection<RecommendationTaskStatus> statuses,
            @Param("threshold") LocalDateTime threshold
    );
}
