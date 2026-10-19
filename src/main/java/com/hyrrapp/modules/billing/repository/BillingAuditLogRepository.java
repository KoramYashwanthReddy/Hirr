package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.BillingAuditLogEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface BillingAuditLogRepository extends JpaRepository<BillingAuditLogEntity, Long> {
    List<BillingAuditLogEntity> findTop50ByOrderByCreatedAtDesc();

    java.util.Optional<BillingAuditLogEntity> findByEventId(String eventId);

    List<BillingAuditLogEntity> findByTargetEntityAndTargetEntityIdOrderByCreatedAtDesc(String targetEntity, String targetEntityId);

    List<BillingAuditLogEntity> findByBillingAccountIdOrderByCreatedAtDesc(Long billingAccountId);

    Page<BillingAuditLogEntity> findByBillingAccountId(Long billingAccountId, Pageable pageable);

    List<BillingAuditLogEntity> findByRequestCorrelationIdOrderByCreatedAtAsc(String requestCorrelationId);

    java.util.Optional<BillingAuditLogEntity> findFirstByChainPartitionKeyOrderByChainSequenceDesc(String chainPartitionKey);

    List<BillingAuditLogEntity> findByChainPartitionKeyAndChainSequenceBetweenOrderByChainSequenceAsc(String chainPartitionKey, Long startSeq, Long endSeq);

    long countByOutcome(String outcome);
    long countBySeverity(String severity);
    long countByAction(String action);
    long countByActionIn(List<String> actions);
    long countByEventCategory(String eventCategory);

    @Query("SELECT a FROM BillingAuditLogEntity a WHERE " +
           "(:search IS NULL OR " +
           " LOWER(a.actorEmail) LIKE :search OR " +
           " LOWER(a.action) LIKE :search OR " +
           " LOWER(COALESCE(a.safeSummary, '')) LIKE :search OR " +
           " LOWER(COALESCE(a.targetEntity, '')) LIKE :search OR " +
           " LOWER(COALESCE(a.eventId, '')) LIKE :search) AND " +
           "(:action IS NULL OR :action = '' OR a.action = :action) AND " +
           "(:outcome IS NULL OR :outcome = '' OR a.outcome = :outcome) AND " +
           "(:severity IS NULL OR :severity = '' OR a.severity = :severity) AND " +
           "(a.createdAt >= :startDate) AND " +
           "(a.createdAt <= :endDate)")
    Page<BillingAuditLogEntity> filterAuditLogs(
            @Param("search") String search,
            @Param("action") String action,
            @Param("outcome") String outcome,
            @Param("severity") String severity,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate,
            Pageable pageable);

    @Query("SELECT a FROM BillingAuditLogEntity a WHERE " +
           "(:search IS NULL OR " +
           " LOWER(a.actorEmail) LIKE :search OR " +
           " LOWER(a.action) LIKE :search OR " +
           " LOWER(COALESCE(a.safeSummary, '')) LIKE :search OR " +
           " LOWER(COALESCE(a.targetEntity, '')) LIKE :search OR " +
           " LOWER(COALESCE(a.eventId, '')) LIKE :search) AND " +
           "(:action IS NULL OR :action = '' OR a.action = :action) AND " +
           "(:outcome IS NULL OR :outcome = '' OR a.outcome = :outcome) AND " +
           "(:severity IS NULL OR :severity = '' OR a.severity = :severity) AND " +
           "(:eventCategory IS NULL OR :eventCategory = '' OR a.eventCategory = :eventCategory) AND " +
           "(:billingAccountId IS NULL OR a.billingAccountId = :billingAccountId) AND " +
           "(a.createdAt >= :startDate) AND " +
           "(a.createdAt <= :endDate)")
    Page<BillingAuditLogEntity> filterAuditLogsAdvanced(
            @Param("search") String search,
            @Param("action") String action,
            @Param("outcome") String outcome,
            @Param("severity") String severity,
            @Param("eventCategory") String eventCategory,
            @Param("billingAccountId") Long billingAccountId,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate,
            Pageable pageable);
}
