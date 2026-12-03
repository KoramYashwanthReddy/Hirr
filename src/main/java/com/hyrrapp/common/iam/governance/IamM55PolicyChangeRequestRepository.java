package com.hyrrapp.common.iam.governance;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import static com.hyrrapp.common.iam.governance.IamGovernanceModels.PolicyRequestStatus;

public interface IamM55PolicyChangeRequestRepository extends JpaRepository<IamM55PolicyChangeRequestEntity, Long> {
    @Query("""
            SELECT r FROM IamM55PolicyChangeRequestEntity r
            WHERE (:tenantId IS NULL OR r.tenantId = :tenantId)
              AND (:status IS NULL OR r.status = :status)
            ORDER BY r.requestedAt DESC, r.id DESC
            """)
    Page<IamM55PolicyChangeRequestEntity> findFiltered(
            @Param("tenantId") Long tenantId,
            @Param("status") PolicyRequestStatus status,
            Pageable pageable
    );

    long countByStatus(PolicyRequestStatus status);
}
