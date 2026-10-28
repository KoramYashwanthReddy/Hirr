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

    java.util.List<ModerationReport> findByTargetTypeAndTargetIdOrderByCreatedAtDesc(String targetType, Long targetId);

    long countByTargetTypeAndTargetId(String targetType, Long targetId);

    long countByTargetTypeAndTargetIdIn(String targetType, java.util.Collection<Long> targetIds);

    long countByTargetTypeAndTargetIdInAndStatus(String targetType, java.util.Collection<Long> targetIds, String status);

    @Query("SELECT r FROM ModerationReport r WHERE " +
           "r.targetType = 'JOB' AND r.targetId IN :jobIds AND " +
           "(:status IS NULL OR :status = '' OR :status = 'ALL' OR UPPER(r.status) = UPPER(:status)) AND " +
           "(:query IS NULL OR :query = '' OR " +
           " LOWER(r.reportCode) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(r.targetTitle) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(r.reporter) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(r.reason) LIKE LOWER(CONCAT('%', :query, '%')))")
    Page<ModerationReport> findJobReportsInJobIds(@Param("jobIds") java.util.Collection<Long> jobIds,
                                                 @Param("query") String query,
                                                 @Param("status") String status,
                                                 Pageable pageable);
}
