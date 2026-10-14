package com.hyrrapp.modules.integration.governance.repository;

import com.hyrrapp.modules.integration.governance.entity.IntegrationRetentionExecution;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface IntegrationRetentionExecutionRepository extends JpaRepository<IntegrationRetentionExecution, Long> {

    @Query("SELECT r FROM IntegrationRetentionExecution r WHERE " +
            "(:isPlatformAdmin = true OR r.companyId = :companyId OR r.companyId IS NULL) " +
            "ORDER BY r.createdAt DESC")
    Page<IntegrationRetentionExecution> findAccessibleExecutions(
            @Param("isPlatformAdmin") boolean isPlatformAdmin,
            @Param("companyId") Long companyId,
            Pageable pageable
    );
}
