package com.hyrrapp.common.iam.sod;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import static com.hyrrapp.common.iam.sod.SodModels.ConflictStatus;

public interface SodConflictRepository extends JpaRepository<SodConflictEntity, Long> {
    @Query("""
            select c from SodConflictEntity c
            where (:tenantId is null or c.tenantId = :tenantId)
              and (:status is null or c.status = :status)
            order by c.detectedAt desc, c.id desc
            """)
    Page<SodConflictEntity> findFiltered(@Param("tenantId") Long tenantId, @Param("status") ConflictStatus status, Pageable pageable);

    long countByStatus(ConflictStatus status);
    long countByTenantIdAndStatus(Long tenantId, ConflictStatus status);
}
