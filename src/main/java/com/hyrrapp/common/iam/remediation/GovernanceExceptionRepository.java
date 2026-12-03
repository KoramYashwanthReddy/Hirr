package com.hyrrapp.common.iam.remediation;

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

import static com.hyrrapp.common.iam.remediation.RemediationModels.ExceptionStatus;

public interface GovernanceExceptionRepository extends JpaRepository<GovernanceExceptionEntity, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from GovernanceExceptionEntity e where e.id = :id")
    Optional<GovernanceExceptionEntity> findByIdForUpdate(@Param("id") Long id);

    Optional<GovernanceExceptionEntity> findByIdempotencyKey(String idempotencyKey);

    @Query("""
            select e from GovernanceExceptionEntity e
            where (:tenantId is null or e.tenantId = :tenantId)
              and (:status is null or e.status = :status)
            order by e.createdAt desc, e.id desc
            """)
    Page<GovernanceExceptionEntity> findFiltered(@Param("tenantId") Long tenantId,
                                                 @Param("status") ExceptionStatus status,
                                                 Pageable pageable);

    List<GovernanceExceptionEntity> findByStatusInAndExpiresAtBefore(Collection<ExceptionStatus> statuses, Instant now);
    long countByStatus(ExceptionStatus status);
    long countByTenantIdAndStatus(Long tenantId, ExceptionStatus status);
    long countByStatusIn(Collection<ExceptionStatus> statuses);
    long countByTenantIdAndStatusIn(Long tenantId, Collection<ExceptionStatus> statuses);
}
