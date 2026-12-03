package com.hyrrapp.common.iam.pam;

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

import static com.hyrrapp.common.iam.pam.PrivilegedAccessModels.*;

public interface PrivilegedSessionRepository extends JpaRepository<PrivilegedSessionEntity, Long> {
    Optional<PrivilegedSessionEntity> findByIdempotencyKey(String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from PrivilegedSessionEntity s where s.id = :id")
    Optional<PrivilegedSessionEntity> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from PrivilegedSessionEntity s where s.status = :status and s.expiresAt <= :now order by s.expiresAt asc, s.id asc")
    List<PrivilegedSessionEntity> findDueForExpiration(@Param("status") PamSessionStatus status,
                                                       @Param("now") Instant now,
                                                       Pageable pageable);

    @Query("""
            select s from PrivilegedSessionEntity s
            where (:tenantId is null or s.tenantId = :tenantId)
              and (:status is null or s.status = :status)
              and (:mode is null or s.accessMode = :mode)
              and (:principalId is null or s.principalId = :principalId)
            order by s.createdAt desc, s.id desc
            """)
    Page<PrivilegedSessionEntity> findFiltered(@Param("tenantId") Long tenantId,
                                               @Param("status") PamSessionStatus status,
                                               @Param("mode") AccessMode mode,
                                               @Param("principalId") Long principalId,
                                               Pageable pageable);

    long countByStatus(PamSessionStatus status);

    long countByTenantIdAndStatus(Long tenantId, PamSessionStatus status);

    long countByAccessModeAndStatus(AccessMode accessMode, PamSessionStatus status);

    long countByTenantIdAndAccessModeAndStatus(Long tenantId, AccessMode accessMode, PamSessionStatus status);

    long countByAccessModeAndReviewStatusIn(AccessMode accessMode, List<ReviewStatus> reviewStatuses);

    long countByTenantIdAndAccessModeAndReviewStatusIn(Long tenantId, AccessMode accessMode, List<ReviewStatus> reviewStatuses);
}
