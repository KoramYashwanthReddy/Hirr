package com.hyrrapp.common.iam.risk;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static com.hyrrapp.common.iam.risk.AccessRiskModels.*;

public interface AccessRiskFindingRepository extends JpaRepository<AccessRiskFindingEntity, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from AccessRiskFindingEntity f where f.id = :id")
    Optional<AccessRiskFindingEntity> findByIdForUpdate(@Param("id") Long id);

    boolean existsByFindingFingerprintAndStatusIn(String findingFingerprint, Collection<FindingStatus> statuses);

    @Query("""
            select f from AccessRiskFindingEntity f
            where (:tenantId is null or f.tenantId = :tenantId)
              and (:status is null or f.status = :status)
              and (:category is null or f.riskCategory = :category)
            order by f.createdAt desc, f.id desc
            """)
    Page<AccessRiskFindingEntity> findFiltered(@Param("tenantId") Long tenantId,
                                               @Param("status") FindingStatus status,
                                               @Param("category") RiskCategory category,
                                               Pageable pageable);

    long countByStatus(FindingStatus status);
    long countByTenantIdAndStatus(Long tenantId, FindingStatus status);
    long countBySeverityInAndStatusIn(List<RiskSeverity> severities, List<FindingStatus> statuses);
    long countByTenantIdAndSeverityInAndStatusIn(Long tenantId, List<RiskSeverity> severities, List<FindingStatus> statuses);
    long countByTelemetryStatus(TelemetryStatus telemetryStatus);
    long countByTenantIdAndTelemetryStatus(Long tenantId, TelemetryStatus telemetryStatus);
}
