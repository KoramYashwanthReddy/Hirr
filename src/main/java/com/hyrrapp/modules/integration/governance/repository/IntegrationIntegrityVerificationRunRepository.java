package com.hyrrapp.modules.integration.governance.repository;

import com.hyrrapp.modules.integration.governance.entity.IntegrationIntegrityVerificationRun;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface IntegrationIntegrityVerificationRunRepository extends JpaRepository<IntegrationIntegrityVerificationRun, Long> {

    @Query("SELECT v FROM IntegrationIntegrityVerificationRun v WHERE " +
            "(:isPlatformAdmin = true OR v.companyId = :companyId OR v.companyId IS NULL) " +
            "ORDER BY v.createdAt DESC")
    Page<IntegrationIntegrityVerificationRun> findAccessibleRuns(
            @Param("isPlatformAdmin") boolean isPlatformAdmin,
            @Param("companyId") Long companyId,
            Pageable pageable
    );

    Optional<IntegrationIntegrityVerificationRun> findFirstByCompanyIdOrderByCreatedAtDesc(Long companyId);

    Optional<IntegrationIntegrityVerificationRun> findFirstByCompanyIdIsNullOrderByCreatedAtDesc();
}
