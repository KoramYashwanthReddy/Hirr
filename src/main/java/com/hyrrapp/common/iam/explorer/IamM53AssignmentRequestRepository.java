package com.hyrrapp.common.iam.explorer;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

import static com.hyrrapp.common.iam.explorer.IamExplorerModels.AssignmentRequestStatus;

public interface IamM53AssignmentRequestRepository extends JpaRepository<IamM53AssignmentRequestEntity, Long> {

    @Query("""
            SELECT r FROM IamM53AssignmentRequestEntity r
            WHERE (:tenantId IS NULL OR r.tenantId = :tenantId)
              AND (:principalId IS NULL OR r.targetPrincipalId = :principalId)
              AND (:status IS NULL OR r.status = :status)
            ORDER BY r.requestedAt DESC, r.id DESC
            """)
    Page<IamM53AssignmentRequestEntity> findFiltered(
            @Param("tenantId") Long tenantId,
            @Param("principalId") Long principalId,
            @Param("status") AssignmentRequestStatus status,
            Pageable pageable
    );

    List<IamM53AssignmentRequestEntity> findTop15ByTargetPrincipalIdOrderByRequestedAtDescIdDesc(Long principalId);
}
