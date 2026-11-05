package com.hyrrapp.notification.decision;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface NotificationDecisionAuditRepository extends JpaRepository<NotificationDecisionAudit, Long> {

    Optional<NotificationDecisionAudit> findByDecisionId(String decisionId);

    Optional<NotificationDecisionAudit> findByNotificationId(Long notificationId);

    @Query("SELECT a FROM NotificationDecisionAudit a WHERE a.notificationId = :notificationId " +
           "AND (:tenantId IS NULL OR a.tenantId = :tenantId)")
    Optional<NotificationDecisionAudit> findByNotificationIdAndTenantSafe(
            @Param("notificationId") Long notificationId,
            @Param("tenantId") Long tenantId);

    @Query("SELECT a FROM NotificationDecisionAudit a WHERE " +
           "(:tenantId IS NULL OR a.tenantId = :tenantId) AND " +
           "(:userId IS NULL OR a.userId = :userId) AND " +
           "(:outcome IS NULL OR a.outcome = :outcome) AND " +
           "(:eventType IS NULL OR a.eventType = :eventType)")
    Page<NotificationDecisionAudit> findTenantSafeFiltered(
            @Param("tenantId") Long tenantId,
            @Param("userId") Long userId,
            @Param("outcome") NotificationDecisionOutcome outcome,
            @Param("eventType") String eventType,
            Pageable pageable);

    @Query("SELECT COUNT(a) FROM NotificationDecisionAudit a WHERE " +
           "(:tenantId IS NULL OR a.tenantId = :tenantId) AND " +
           "a.evaluatedAt >= :since")
    long countSince(@Param("tenantId") Long tenantId, @Param("since") LocalDateTime since);

    @Query("SELECT COUNT(a) FROM NotificationDecisionAudit a WHERE " +
           "(:tenantId IS NULL OR a.tenantId = :tenantId) AND " +
           "a.outcome = :outcome AND " +
           "a.evaluatedAt >= :since")
    long countByOutcomeSince(
            @Param("tenantId") Long tenantId,
            @Param("outcome") NotificationDecisionOutcome outcome,
            @Param("since") LocalDateTime since);

    @Query("SELECT COUNT(a) FROM NotificationDecisionAudit a WHERE " +
           "(:tenantId IS NULL OR a.tenantId = :tenantId) AND " +
           "a.reasonCodes LIKE %:reasonCode% AND " +
           "a.evaluatedAt >= :since")
    long countByReasonCodeSince(
            @Param("tenantId") Long tenantId,
            @Param("reasonCode") String reasonCode,
            @Param("since") LocalDateTime since);
}

