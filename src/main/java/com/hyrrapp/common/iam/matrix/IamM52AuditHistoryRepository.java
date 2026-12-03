package com.hyrrapp.common.iam.matrix;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface IamM52AuditHistoryRepository extends JpaRepository<IamM52AuditHistoryEntity, Long> {
    @Query("""
            SELECT a FROM IamM52AuditHistoryEntity a
            WHERE (:tenantId IS NULL OR a.tenantId = :tenantId)
              AND (:targetId IS NULL OR a.targetId = :targetId)
            ORDER BY a.occurredAt DESC, a.id DESC
            """)
    Page<IamM52AuditHistoryEntity> findFiltered(
            @Param("tenantId") Long tenantId,
            @Param("targetId") String targetId,
            Pageable pageable
    );

    List<IamM52AuditHistoryEntity> findTop20ByTargetIdOrderByOccurredAtDescIdDesc(String targetId);
}
