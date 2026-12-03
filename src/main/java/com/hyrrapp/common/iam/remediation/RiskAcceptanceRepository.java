package com.hyrrapp.common.iam.remediation;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

import static com.hyrrapp.common.iam.remediation.RemediationModels.RiskAcceptanceStatus;

public interface RiskAcceptanceRepository extends JpaRepository<RiskAcceptanceEntity, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from RiskAcceptanceEntity r where r.id = :id")
    Optional<RiskAcceptanceEntity> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            select r from RiskAcceptanceEntity r
            where (:tenantId is null or r.tenantId = :tenantId)
              and (:status is null or r.status = :status)
            order by r.createdAt desc, r.id desc
            """)
    Page<RiskAcceptanceEntity> findFiltered(@Param("tenantId") Long tenantId,
                                            @Param("status") RiskAcceptanceStatus status,
                                            Pageable pageable);

    long countByStatus(RiskAcceptanceStatus status);
    long countByTenantIdAndStatus(Long tenantId, RiskAcceptanceStatus status);
}
