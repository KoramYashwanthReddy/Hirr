package com.hyrrapp.modules.support.knowledge.quality.repository;

import com.hyrrapp.modules.support.knowledge.quality.entity.SupportKnowledgeReviewScheduleEntity;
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
public interface SupportKnowledgeReviewScheduleRepository extends JpaRepository<SupportKnowledgeReviewScheduleEntity, Long> {

    Optional<SupportKnowledgeReviewScheduleEntity> findByScheduleId(String scheduleId);

    Optional<SupportKnowledgeReviewScheduleEntity> findByArticleId(String articleId);

    long countByReviewStatus(String reviewStatus);

    @Query("SELECT COUNT(s) FROM SupportKnowledgeReviewScheduleEntity s WHERE s.nextReviewDueAt < :now")
    long countOverdueReviews(@Param("now") LocalDateTime now);

    @Query("SELECT COUNT(s) FROM SupportKnowledgeReviewScheduleEntity s WHERE s.nextReviewDueAt >= :now AND s.nextReviewDueAt <= :soonThreshold")
    long countDueSoonReviews(@Param("now") LocalDateTime now, @Param("soonThreshold") LocalDateTime soonThreshold);

    @Query("SELECT s FROM SupportKnowledgeReviewScheduleEntity s WHERE " +
            "(:status IS NULL OR s.reviewStatus = :status) AND " +
            "(:isOverdue IS NULL OR (:isOverdue = true AND s.nextReviewDueAt < :now) OR (:isOverdue = false AND s.nextReviewDueAt >= :now))")
    Page<SupportKnowledgeReviewScheduleEntity> searchReviewSchedules(
            @Param("status") String status,
            @Param("isOverdue") Boolean isOverdue,
            @Param("now") LocalDateTime now,
            Pageable pageable
    );

    List<SupportKnowledgeReviewScheduleEntity> findByNextReviewDueAtBefore(LocalDateTime threshold);
}

