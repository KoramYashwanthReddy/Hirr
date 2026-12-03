package com.hyrrapp.common.iam.admin;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface IamAdminActivityHistoryRepository extends JpaRepository<IamAdminActivityHistoryEntity, Long> {

    @Query("""
            SELECT a FROM IamAdminActivityHistoryEntity a
            WHERE (:tenantId IS NULL OR a.tenantId = :tenantId)
              AND (:targetType IS NULL OR a.targetType = :targetType)
              AND (:targetId IS NULL OR a.targetId = :targetId)
            ORDER BY a.occurredAt DESC, a.id DESC
            """)
    Page<IamAdminActivityHistoryEntity> findFiltered(
            @Param("tenantId") Long tenantId,
            @Param("targetType") String targetType,
            @Param("targetId") String targetId,
            Pageable pageable);

    List<IamAdminActivityHistoryEntity> findTop20ByTargetTypeAndTargetIdOrderByOccurredAtDescIdDesc(
            String targetType,
            String targetId);
}
