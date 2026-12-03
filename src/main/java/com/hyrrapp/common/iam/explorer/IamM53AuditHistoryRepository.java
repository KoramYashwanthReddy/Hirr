package com.hyrrapp.common.iam.explorer;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface IamM53AuditHistoryRepository extends JpaRepository<IamM53AuditHistoryEntity, Long> {

    @Query("""
            SELECT a FROM IamM53AuditHistoryEntity a
            WHERE (:tenantId IS NULL OR a.tenantId = :tenantId)
              AND (:targetId IS NULL OR a.targetId = :targetId)
            ORDER BY a.occurredAt DESC, a.id DESC
            """)
    Page<IamM53AuditHistoryEntity> findFiltered(
            @Param("tenantId") Long tenantId,
            @Param("targetId") String targetId,
            Pageable pageable
    );

    List<IamM53AuditHistoryEntity> findTop20ByTargetIdOrderByOccurredAtDescIdDesc(String targetId);
}
