package com.hyrrapp.common.iam.compliance;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static com.hyrrapp.common.iam.compliance.ComplianceGovernanceModels.*;

public interface ComplianceControlRepository extends JpaRepository<ComplianceControlEntity, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from ComplianceControlEntity c where c.id = :id")
    Optional<ComplianceControlEntity> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            select c from ComplianceControlEntity c
            where (:tenantId is null or c.tenantId = :tenantId)
              and (:frameworkCode is null or c.frameworkCode = :frameworkCode)
              and (:state is null or c.implementationState = :state)
            order by c.createdAt desc, c.id desc
            """)
    Page<ComplianceControlEntity> findFiltered(@Param("tenantId") Long tenantId,
                                               @Param("frameworkCode") FrameworkCode frameworkCode,
                                               @Param("state") ImplementationState state,
                                               Pageable pageable);

    List<ComplianceControlEntity> findByReviewDueAtBefore(Instant now);
    long countByImplementationState(ImplementationState state);
    long countByTenantIdAndImplementationState(Long tenantId, ImplementationState state);
    long countByEffectivenessStatus(EffectivenessStatus status);
    long countByTenantIdAndEffectivenessStatus(Long tenantId, EffectivenessStatus status);
}
