package com.hyrrapp.common.iam.compliance;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static com.hyrrapp.common.iam.compliance.ComplianceGovernanceModels.EvidenceStatus;

public interface ComplianceEvidenceRepository extends JpaRepository<ComplianceEvidenceEntity, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from ComplianceEvidenceEntity e where e.id = :id")
    Optional<ComplianceEvidenceEntity> findByIdForUpdate(@Param("id") Long id);

    List<ComplianceEvidenceEntity> findByControlIdOrderByCollectedAtDescIdDesc(Long controlId);

    @Query("""
            select e from ComplianceEvidenceEntity e
            where (:tenantId is null or e.tenantId = :tenantId)
              and (:controlId is null or e.controlId = :controlId)
              and (:status is null or e.evidenceStatus = :status)
            order by e.collectedAt desc, e.id desc
            """)
    Page<ComplianceEvidenceEntity> findFiltered(@Param("tenantId") Long tenantId,
                                                @Param("controlId") Long controlId,
                                                @Param("status") EvidenceStatus status,
                                                Pageable pageable);

    List<ComplianceEvidenceEntity> findByEvidenceStatusInAndExpiresAtBefore(Collection<EvidenceStatus> statuses, Instant now);
    long countByEvidenceStatus(EvidenceStatus status);
    long countByTenantIdAndEvidenceStatus(Long tenantId, EvidenceStatus status);
    long countByEvidenceStatusIn(Collection<EvidenceStatus> statuses);
    long countByTenantIdAndEvidenceStatusIn(Long tenantId, Collection<EvidenceStatus> statuses);
    long countByLegalHoldTrue();
    long countByTenantIdAndLegalHoldTrue(Long tenantId);
}
