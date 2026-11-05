package com.hyrrapp.notification.automation;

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
public interface NotificationAutomationExecutionRepository extends JpaRepository<NotificationAutomationExecution, Long> {

    Optional<NotificationAutomationExecution> findByExecutionId(String executionId);

    Optional<NotificationAutomationExecution> findByIdempotencyKey(String idempotencyKey);

    @Query("SELECT e FROM NotificationAutomationExecution e WHERE e.ruleId = :ruleId " +
           "AND (:tenantId IS NULL OR e.tenantId IS NULL OR e.tenantId = :tenantId)")
    Page<NotificationAutomationExecution> findByRuleIdAndTenantSafe(
            @Param("ruleId") Long ruleId,
            @Param("tenantId") Long tenantId,
            Pageable pageable);

    @Query("SELECT e FROM NotificationAutomationExecution e WHERE " +
           "(:tenantId IS NULL OR e.tenantId IS NULL OR e.tenantId = :tenantId) AND " +
           "(:status IS NULL OR e.status = :status)")
    Page<NotificationAutomationExecution> findTenantSafe(
            @Param("tenantId") Long tenantId,
            @Param("status") ExecutionStatus status,
            Pageable pageable);

    @Query("SELECT e FROM NotificationAutomationExecution e WHERE " +
           "e.status = com.hyrrapp.notification.automation.ExecutionStatus.PENDING AND " +
           "e.scheduledTime <= :now ORDER BY e.scheduledTime ASC")
    List<NotificationAutomationExecution> findPendingScheduledExecutions(
            @Param("now") LocalDateTime now,
            Pageable pageable);
}

