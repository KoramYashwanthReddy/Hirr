package com.hyrrapp.common.iam.sod;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

import static com.hyrrapp.common.iam.sod.SodModels.DualControlStatus;

public interface DualControlRequestRepository extends JpaRepository<DualControlRequestEntity, Long> {
    Optional<DualControlRequestEntity> findByIdempotencyKey(String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from DualControlRequestEntity r where r.id = :id")
    Optional<DualControlRequestEntity> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            select r from DualControlRequestEntity r
            where (:tenantId is null or r.tenantId = :tenantId)
              and (:status is null or r.status = :status)
            order by r.createdAt desc, r.id desc
            """)
    Page<DualControlRequestEntity> findFiltered(@Param("tenantId") Long tenantId, @Param("status") DualControlStatus status, Pageable pageable);

    List<DualControlRequestEntity> findByTargetPrincipalIdAndStatus(Long targetPrincipalId, DualControlStatus status);
    long countByStatus(DualControlStatus status);
    long countByTenantIdAndStatus(Long tenantId, DualControlStatus status);
}
