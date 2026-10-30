package com.hyrrapp.modules.candidate.planner.repository;

import com.hyrrapp.modules.candidate.planner.entity.ApplicationPriorityLevel;
import com.hyrrapp.modules.candidate.planner.entity.CandidatePlannerTask;
import com.hyrrapp.modules.candidate.planner.entity.PlannerTaskCategory;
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
public interface CandidatePlannerTaskRepository extends JpaRepository<CandidatePlannerTask, Long> {

    Optional<CandidatePlannerTask> findByIdAndUserId(Long id, Long userId);

    List<CandidatePlannerTask> findByUserIdOrderByDueDateAscCreatedAtDesc(Long userId);

    List<CandidatePlannerTask> findByUserIdAndIsCompletedOrderByDueDateAsc(Long userId, boolean isCompleted);

    List<CandidatePlannerTask> findByUserIdAndApplicationIdOrderByCreatedAtDesc(Long userId, Long applicationId);

    long countByUserId(Long userId);

    long countByUserIdAndIsCompleted(Long userId, boolean isCompleted);

    long countByUserIdAndIsCompletedFalseAndDueDateBefore(Long userId, LocalDateTime now);

    long countByUserIdAndIsCompletedTrueAndCompletedAtAfter(Long userId, LocalDateTime since);

    @Query("SELECT t FROM CandidatePlannerTask t WHERE t.userId = :userId " +
           "AND (:isCompleted IS NULL OR t.isCompleted = :isCompleted) " +
           "AND (:category IS NULL OR t.category = :category) " +
           "AND (:priority IS NULL OR t.priority = :priority) " +
           "AND (:applicationId IS NULL OR t.applicationId = :applicationId) " +
           "AND (:isOverdue IS NULL OR (:isOverdue = true AND t.isCompleted = false AND t.dueDate IS NOT NULL AND t.dueDate < :now) " +
           "     OR (:isOverdue = false AND (t.isCompleted = true OR t.dueDate IS NULL OR t.dueDate >= :now))) " +
           "ORDER BY t.dueDate ASC NULLS LAST, t.createdAt DESC")
    Page<CandidatePlannerTask> findFilteredTasks(
            @Param("userId") Long userId,
            @Param("isCompleted") Boolean isCompleted,
            @Param("category") PlannerTaskCategory category,
            @Param("priority") ApplicationPriorityLevel priority,
            @Param("applicationId") Long applicationId,
            @Param("isOverdue") Boolean isOverdue,
            @Param("now") LocalDateTime now,
            Pageable pageable
    );
}

