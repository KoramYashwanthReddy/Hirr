package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.VerificationReportExport;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface VerificationReportExportRepository extends JpaRepository<VerificationReportExport, Long> {

    Optional<VerificationReportExport> findByExportId(String exportId);

    Page<VerificationReportExport> findByRequestedByUserIdOrderByCreatedAtDesc(Long requestedByUserId, Pageable pageable);

    Page<VerificationReportExport> findByCompanyIdOrderByCreatedAtDesc(Long companyId, Pageable pageable);

    Page<VerificationReportExport> findAllByOrderByCreatedAtDesc(Pageable pageable);

    @Modifying
    @Query("DELETE FROM VerificationReportExport e WHERE e.expiresAt IS NOT NULL AND e.expiresAt < :now")
    int deleteExpiredExports(@Param("now") LocalDateTime now);
}
