package com.hyrrapp.common.iam.admin;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

import static com.hyrrapp.common.iam.admin.IamAdminModels.RoleChangeRequestStatus;

public interface IamAdminRoleChangeRequestRepository extends JpaRepository<IamAdminRoleChangeRequestEntity, Long> {

    @Query("""
            SELECT r FROM IamAdminRoleChangeRequestEntity r
            WHERE (:tenantId IS NULL OR r.tenantId = :tenantId)
              AND (:status IS NULL OR r.status = :status)
              AND (:targetRoleId IS NULL OR r.targetRoleId = :targetRoleId)
            ORDER BY r.requestedAt DESC, r.id DESC
            """)
    Page<IamAdminRoleChangeRequestEntity> findFiltered(
            @Param("tenantId") Long tenantId,
            @Param("status") RoleChangeRequestStatus status,
            @Param("targetRoleId") Long targetRoleId,
            Pageable pageable);

    List<IamAdminRoleChangeRequestEntity> findTop20ByTargetRoleIdOrderByRequestedAtDescIdDesc(Long targetRoleId);

    long countByStatus(RoleChangeRequestStatus status);

    long countByTenantIdAndStatus(Long tenantId, RoleChangeRequestStatus status);
}
