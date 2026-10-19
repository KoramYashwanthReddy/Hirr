package com.hyrrapp.modules.billing.reconciliation;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ReconciliationDiscrepancyRepository extends JpaRepository<ReconciliationDiscrepancyEntity, Long> {

    Optional<ReconciliationDiscrepancyEntity> findByDiscrepancyRef(String discrepancyRef);

    List<ReconciliationDiscrepancyEntity> findByRunId(Long runId);

    List<ReconciliationDiscrepancyEntity> findByStatus(DiscrepancyStatus status);

    List<ReconciliationDiscrepancyEntity> findByStatusIn(Collection<DiscrepancyStatus> statuses);

    @Query("SELECT d FROM ReconciliationDiscrepancyEntity d WHERE d.entityType = :entityType AND d.entityId = :entityId AND d.detectionRule = :detectionRule AND d.status NOT IN ('RESOLVED', 'IGNORED_WITH_APPROVAL')")
    Optional<ReconciliationDiscrepancyEntity> findOpenDiscrepancy(
            @Param("entityType") String entityType,
            @Param("entityId") Long entityId,
            @Param("detectionRule") String detectionRule
    );

    @Query("SELECT d FROM ReconciliationDiscrepancyEntity d WHERE " +
           "(:category IS NULL OR d.category = :category) AND " +
           "(:severity IS NULL OR d.severity = :severity) AND " +
           "(:status IS NULL OR d.status = :status) AND " +
           "(:search IS NULL OR LOWER(d.discrepancyRef) LIKE :search " +
           "OR LOWER(d.detectionRule) LIKE :search " +
           "OR LOWER(d.evidenceSummary) LIKE :search " +
           "OR CAST(d.entityId AS string) LIKE :search) " +
           "ORDER BY d.createdAt DESC")
    Page<ReconciliationDiscrepancyEntity> filterDiscrepancies(
            @Param("category") DiscrepancyCategory category,
            @Param("severity") DiscrepancySeverity severity,
            @Param("status") DiscrepancyStatus status,
            @Param("search") String search,
            Pageable pageable
    );

    long countByStatus(DiscrepancyStatus status);

    long countBySeverity(DiscrepancySeverity severity);

    long countByStatusIn(Collection<DiscrepancyStatus> statuses);

    long countBySeverityAndStatusIn(DiscrepancySeverity severity, Collection<DiscrepancyStatus> statuses);

    List<ReconciliationDiscrepancyEntity> findByCategoryAndStatus(DiscrepancyCategory category, DiscrepancyStatus status);

    long countByCategoryAndStatus(DiscrepancyCategory category, DiscrepancyStatus status);

    Optional<ReconciliationDiscrepancyEntity> findByFingerprint(String fingerprint);

    @Query("SELECT d FROM ReconciliationDiscrepancyEntity d WHERE d.fingerprint = :fingerprint AND d.status NOT IN :terminalStatuses")
    Optional<ReconciliationDiscrepancyEntity> findActiveByFingerprint(
            @Param("fingerprint") String fingerprint,
            @Param("terminalStatuses") Collection<DiscrepancyStatus> terminalStatuses
    );

    long countBySlaBreachedTrueAndStatusNotIn(Collection<DiscrepancyStatus> terminalStatuses);

    long countByCategory(DiscrepancyCategory category);

    List<ReconciliationDiscrepancyEntity> findByStatusNotIn(Collection<DiscrepancyStatus> statuses);
}
