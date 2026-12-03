package com.hyrrapp.common.iam.pam;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import static com.hyrrapp.common.iam.pam.PrivilegedAccessModels.EligibilityStatus;

public interface PrivilegedEligibilityRepository extends JpaRepository<PrivilegedEligibilityEntity, Long> {
    @Query("""
            select e from PrivilegedEligibilityEntity e
            where (:tenantId is null or e.tenantId = :tenantId)
              and (:status is null or e.status = :status)
              and (:principalId is null or e.principalId = :principalId)
            order by e.createdAt desc, e.id desc
            """)
    Page<PrivilegedEligibilityEntity> findFiltered(@Param("tenantId") Long tenantId,
                                                   @Param("status") EligibilityStatus status,
                                                   @Param("principalId") Long principalId,
                                                   Pageable pageable);

    long countByStatus(EligibilityStatus status);

    long countByTenantIdAndStatus(Long tenantId, EligibilityStatus status);
}
