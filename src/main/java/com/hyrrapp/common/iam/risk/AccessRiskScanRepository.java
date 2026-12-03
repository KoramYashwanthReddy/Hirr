package com.hyrrapp.common.iam.risk;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AccessRiskScanRepository extends JpaRepository<AccessRiskScanEntity, Long> {
    Optional<AccessRiskScanEntity> findByIdempotencyKey(String idempotencyKey);

    @Query("select s from AccessRiskScanEntity s where (:tenantId is null or s.tenantId = :tenantId) order by s.startedAt desc, s.id desc")
    Page<AccessRiskScanEntity> findFiltered(@Param("tenantId") Long tenantId, Pageable pageable);
}
