package com.hyrrapp.modules.superadmin.repository;

import com.hyrrapp.modules.superadmin.entity.ModerationReport;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ModerationReportRepository extends JpaRepository<ModerationReport, Long> {

    Optional<ModerationReport> findByReportCode(String reportCode);

    @Query("SELECT r FROM ModerationReport r WHERE " +
           "(:tab IS NULL OR :tab = '' OR :tab = 'all' OR " +
           " (:tab = 'USER' AND r.targetType = 'USER') OR " +
           " (:tab = 'JOB' AND r.targetType = 'JOB') OR " +
           " (:tab = 'COMPANY' AND r.targetType = 'COMPANY') OR " +
           " (:tab = 'RESOLVED' AND r.status = 'RESOLVED')) AND " +
           "(:query IS NULL OR :query = '' OR " +
           " LOWER(r.reportCode) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(r.targetTitle) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(r.reporter) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(r.reason) LIKE LOWER(CONCAT('%', :query, '%')))")
    Page<ModerationReport> findReportsWithFilter(@Param("query") String query, @Param("tab") String tab, Pageable pageable);

    long countByTargetType(String targetType);

    long countByStatus(String status);
}
