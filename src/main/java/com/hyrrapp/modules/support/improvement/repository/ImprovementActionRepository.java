package com.hyrrapp.modules.support.improvement.repository;

import com.hyrrapp.modules.support.improvement.entity.ImprovementActionEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface ImprovementActionRepository extends JpaRepository<ImprovementActionEntity, Long> {

    Optional<ImprovementActionEntity> findByActionId(String actionId);

    List<ImprovementActionEntity> findByPlan_PlanIdOrderByCreatedAtAsc(String planId);

    @Query("SELECT a FROM ImprovementActionEntity a WHERE " +
           "(:assignedOwnerId IS NULL OR a.assignedOwnerId = :assignedOwnerId) AND " +
           "(:status IS NULL OR a.status = :status) " +
           "ORDER BY a.dueDate ASC NULLS LAST")
    Page<ImprovementActionEntity> searchActions(
            @Param("assignedOwnerId") Long assignedOwnerId,
            @Param("status") String status,
            Pageable pageable);

    @Query("SELECT COUNT(a) FROM ImprovementActionEntity a WHERE a.status IN ('OPEN', 'IN_PROGRESS')")
    long countOpenActions();

    @Query("SELECT COUNT(a) FROM ImprovementActionEntity a WHERE a.status IN ('OPEN', 'IN_PROGRESS') AND a.dueDate < :today")
    long countOverdueActions(@Param("today") LocalDate today);
}

