package com.hyrrapp.modules.integration.governance.repository;

import com.hyrrapp.modules.integration.governance.entity.IntegrationGovernanceAuditLog;
import com.hyrrapp.modules.integration.governance.model.GovernanceEventSeverity;
import com.hyrrapp.modules.integration.governance.model.GovernanceEventType;
import com.hyrrapp.modules.integration.governance.model.GovernanceOutcome;
import com.hyrrapp.modules.integration.model.IntegrationScope;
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
public interface IntegrationGovernanceAuditLogRepository extends JpaRepository<IntegrationGovernanceAuditLog, Long> {

    Optional<IntegrationGovernanceAuditLog> findTopByScopeAndCompanyIdOrderBySequenceNumberDesc(
            IntegrationScope scope,
            Long companyId
    );

    Optional<IntegrationGovernanceAuditLog> findTopByScopeAndCompanyIdIsNullOrderBySequenceNumberDesc(
            IntegrationScope scope
    );

    List<IntegrationGovernanceAuditLog> findByScopeAndCompanyIdOrderBySequenceNumberAsc(
            IntegrationScope scope,
            Long companyId
    );

    List<IntegrationGovernanceAuditLog> findByScopeAndCompanyIdIsNullOrderBySequenceNumberAsc(
            IntegrationScope scope
    );

    @Query("SELECT a FROM IntegrationGovernanceAuditLog a WHERE " +
            "(:isPlatformAdmin = true OR a.companyId = :companyId OR (a.scope = 'PLATFORM' AND a.companyId IS NULL)) AND " +
            "(:eventType IS NULL OR a.eventType = :eventType) AND " +
            "(:severity IS NULL OR a.severity = :severity) AND " +
            "(:outcome IS NULL OR a.outcome = :outcome) AND " +
            "(:resourceType IS NULL OR a.resourceType = :resourceType) AND " +
            "(:from IS NULL OR a.createdAt >= :from) AND " +
            "(:to IS NULL OR a.createdAt <= :to) AND " +
            "(:query IS NULL OR LOWER(a.actionSummary) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(a.actorEmail) LIKE LOWER(CONCAT('%', :query, '%')))")
    Page<IntegrationGovernanceAuditLog> searchAuditLogs(
            @Param("isPlatformAdmin") boolean isPlatformAdmin,
            @Param("companyId") Long companyId,
            @Param("eventType") GovernanceEventType eventType,
            @Param("severity") GovernanceEventSeverity severity,
            @Param("outcome") GovernanceOutcome outcome,
            @Param("resourceType") String resourceType,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            @Param("query") String query,
            Pageable pageable
    );

    @Query("SELECT COUNT(a) FROM IntegrationGovernanceAuditLog a WHERE " +
            "(:isPlatformAdmin = true OR a.companyId = :companyId) AND " +
            "a.createdAt < :cutoffDate AND a.legalHold = false")
    long countEligibleForRetention(
            @Param("isPlatformAdmin") boolean isPlatformAdmin,
            @Param("companyId") Long companyId,
            @Param("cutoffDate") LocalDateTime cutoffDate
    );

    @Query("SELECT a FROM IntegrationGovernanceAuditLog a WHERE " +
            "(:isPlatformAdmin = true OR a.companyId = :companyId) AND " +
            "a.createdAt < :cutoffDate AND a.legalHold = false ORDER BY a.createdAt ASC")
    List<IntegrationGovernanceAuditLog> findEligibleForRetention(
            @Param("isPlatformAdmin") boolean isPlatformAdmin,
            @Param("companyId") Long companyId,
            @Param("cutoffDate") LocalDateTime cutoffDate,
            Pageable pageable
    );

    @Query("SELECT COUNT(a) FROM IntegrationGovernanceAuditLog a WHERE " +
            "(:isPlatformAdmin = true OR a.companyId = :companyId)")
    long countAccessibleRecords(
            @Param("isPlatformAdmin") boolean isPlatformAdmin,
            @Param("companyId") Long companyId
    );

    @Query("SELECT COUNT(a) FROM IntegrationGovernanceAuditLog a WHERE " +
            "(:isPlatformAdmin = true OR a.companyId = :companyId) AND a.severity = :severity")
    long countBySeverity(
            @Param("isPlatformAdmin") boolean isPlatformAdmin,
            @Param("companyId") Long companyId,
            @Param("severity") GovernanceEventSeverity severity
    );

    @Query("SELECT COUNT(a) FROM IntegrationGovernanceAuditLog a WHERE " +
            "(:isPlatformAdmin = true OR a.companyId = :companyId) AND a.outcome = :outcome")
    long countByOutcome(
            @Param("isPlatformAdmin") boolean isPlatformAdmin,
            @Param("companyId") Long companyId,
            @Param("outcome") GovernanceOutcome outcome
    );

    @Query("SELECT COUNT(a) FROM IntegrationGovernanceAuditLog a WHERE " +
            "(:isPlatformAdmin = true OR a.companyId = :companyId) AND a.legalHold = true")
    long countLegalHold(
            @Param("isPlatformAdmin") boolean isPlatformAdmin,
            @Param("companyId") Long companyId
    );
}
