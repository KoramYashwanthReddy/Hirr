package com.hyrrapp.common.iam.sod;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

import static com.hyrrapp.common.iam.sod.SodModels.SodRuleStatus;

public interface SodRuleRepository extends JpaRepository<SodRuleEntity, Long> {
    @Query("""
            select r from SodRuleEntity r
            where r.status = :status
              and (r.tenantId is null or r.tenantId = :tenantId)
            order by r.id asc
            """)
    List<SodRuleEntity> findActiveApplicable(@Param("status") SodRuleStatus status, @Param("tenantId") Long tenantId);

    @Query("""
            select r from SodRuleEntity r
            where (:tenantId is null or r.tenantId = :tenantId)
              and (:status is null or r.status = :status)
            order by r.createdAt desc, r.id desc
            """)
    Page<SodRuleEntity> findFiltered(@Param("tenantId") Long tenantId, @Param("status") SodRuleStatus status, Pageable pageable);

    long countByStatus(SodRuleStatus status);
    long countByTenantIdAndStatus(Long tenantId, SodRuleStatus status);
}
