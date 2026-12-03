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

import static com.hyrrapp.common.iam.remediation.RemediationModels.RemediationCaseStatus;

public interface RemediationCaseRepository extends JpaRepository<RemediationCaseEntity, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from RemediationCaseEntity c where c.id = :id")
    Optional<RemediationCaseEntity> findByIdForUpdate(@Param("id") Long id);

    Optional<RemediationCaseEntity> findByIdempotencyKey(String idempotencyKey);

    @Query("""
            select c from RemediationCaseEntity c
            where (:tenantId is null or c.tenantId = :tenantId)
              and (:status is null or c.status = :status)
            order by c.createdAt desc, c.id desc
            """)
    Page<RemediationCaseEntity> findFiltered(@Param("tenantId") Long tenantId,
                                             @Param("status") RemediationCaseStatus status,
                                             Pageable pageable);

    List<RemediationCaseEntity> findByStatusInAndDueAtBefore(Collection<RemediationCaseStatus> statuses, Instant now);
    long countByStatus(RemediationCaseStatus status);
    long countByTenantIdAndStatus(Long tenantId, RemediationCaseStatus status);
}
