package com.hyrrapp.modules.jobs.authenticity.repository;

import com.hyrrapp.modules.jobs.authenticity.entity.JobFraudReport;
import com.hyrrapp.modules.jobs.authenticity.enums.JobFraudReportCategory;
import com.hyrrapp.modules.jobs.authenticity.enums.JobFraudReportStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface JobFraudReportRepository extends JpaRepository<JobFraudReport, Long> {

    Optional<JobFraudReport> findByReportCode(String reportCode);

    List<JobFraudReport> findByJobIdOrderByCreatedAtDesc(Long jobId);

    Page<JobFraudReport> findByReporterUserIdOrderByCreatedAtDesc(Long reporterUserId, Pageable pageable);

    List<JobFraudReport> findByReporterUserIdOrderByCreatedAtDesc(Long reporterUserId);

    long countByReporterUserIdAndCreatedAtAfter(Long reporterUserId, LocalDateTime after);

    boolean existsByJobIdAndReporterUserIdAndStatusNotIn(Long jobId, Long reporterUserId, Collection<JobFraudReportStatus> terminalStatuses);

    long countByJobId(Long jobId);

    long countByStatus(JobFraudReportStatus status);

    @Query("SELECT r FROM JobFraudReport r WHERE " +
           "(:status IS NULL OR r.status = :status) AND " +
           "(:category IS NULL OR r.category = :category) AND " +
           "(:jobId IS NULL OR r.jobId = :jobId) AND " +
           "(:query IS NULL OR :query = '' OR " +
           " LOWER(r.reportCode) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(r.description) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(r.reporterEmail) LIKE LOWER(CONCAT('%', :query, '%')))")
    Page<JobFraudReport> findFiltered(
            @Param("status") JobFraudReportStatus status,
            @Param("category") JobFraudReportCategory category,
            @Param("jobId") Long jobId,
            @Param("query") String query,
            Pageable pageable
    );
}
