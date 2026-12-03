package com.hyrrapp.common.iam.jml;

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

import static com.hyrrapp.common.iam.jml.JmlModels.JmlCaseStatus;
import static com.hyrrapp.common.iam.jml.JmlModels.JmlCaseType;

public interface JmlCaseRepository extends JpaRepository<JmlCaseEntity, Long> {
    Optional<JmlCaseEntity> findByIdempotencyKey(String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from JmlCaseEntity c where c.id = :id")
    Optional<JmlCaseEntity> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from JmlCaseEntity c where c.status = :status and c.effectiveAt <= :now order by c.effectiveAt asc, c.id asc")
    List<JmlCaseEntity> findDueScheduled(@Param("status") JmlCaseStatus status, @Param("now") Instant now, Pageable pageable);

    @Query("""
            select c from JmlCaseEntity c
            where (:tenantId is null or c.tenantId = :tenantId)
              and (:caseType is null or c.caseType = :caseType)
              and (:status is null or c.status = :status)
              and (:principalId is null or c.principalId = :principalId)
            order by c.createdAt desc, c.id desc
            """)
    Page<JmlCaseEntity> findFiltered(@Param("tenantId") Long tenantId,
                                     @Param("caseType") JmlCaseType caseType,
                                     @Param("status") JmlCaseStatus status,
                                     @Param("principalId") Long principalId,
                                     Pageable pageable);

    Optional<JmlCaseEntity> findTopByPrincipalIdOrderByEventSequenceDescIdDesc(Long principalId);

    long countByStatus(JmlCaseStatus status);
    long countByTenantIdAndStatus(Long tenantId, JmlCaseStatus status);
    long countByCaseType(JmlCaseType caseType);
    long countByTenantIdAndCaseType(Long tenantId, JmlCaseType caseType);
}
