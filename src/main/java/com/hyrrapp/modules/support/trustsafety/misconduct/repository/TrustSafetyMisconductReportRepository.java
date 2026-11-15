package com.hyrrapp.modules.support.trustsafety.misconduct.repository;

import com.hyrrapp.modules.support.trustsafety.misconduct.entity.TrustSafetyMisconductReportEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface TrustSafetyMisconductReportRepository extends JpaRepository<TrustSafetyMisconductReportEntity, Long> {

    Optional<TrustSafetyMisconductReportEntity> findByReportReference(String reportReference);

    Page<TrustSafetyMisconductReportEntity> findByReporterUserId(Long reporterUserId, Pageable pageable);

    List<TrustSafetyMisconductReportEntity> findByReporterUserIdOrderByCreatedAtDesc(Long reporterUserId);

    Page<TrustSafetyMisconductReportEntity> findByStatus(String status, Pageable pageable);

    Page<TrustSafetyMisconductReportEntity> findByPriority(String priority, Pageable pageable);

    Page<TrustSafetyMisconductReportEntity> findByReportType(String reportType, Pageable pageable);

    Page<TrustSafetyMisconductReportEntity> findByReportCategory(String reportCategory, Pageable pageable);

    List<TrustSafetyMisconductReportEntity> findByTargetTypeAndTargetId(String targetType, Long targetId);

    List<TrustSafetyMisconductReportEntity> findByInvestigationId(Long investigationId);

    List<TrustSafetyMisconductReportEntity> findByModule72InvestigationId(Long module72InvestigationId);

    // Duplicate detection helper: check if same reporter filed on same target & category recently
    @Query("SELECT r FROM TrustSafetyMisconductReportEntity r WHERE r.reporterUserId = :reporterUserId " +
            "AND r.targetType = :targetType AND r.targetId = :targetId " +
            "AND r.reportCategory = :category AND r.createdAt >= :since")
    List<TrustSafetyMisconductReportEntity> findPotentialDuplicates(
            @Param("reporterUserId") Long reporterUserId,
            @Param("targetType") String targetType,
            @Param("targetId") Long targetId,
            @Param("category") String category,
            @Param("since") LocalDateTime since);

    // Queue: Awaiting Triage
    @Query("SELECT r FROM TrustSafetyMisconductReportEntity r WHERE r.status IN ('SUBMITTED', 'AWAITING_TRIAGE')")
    Page<TrustSafetyMisconductReportEntity> findAwaitingTriage(Pageable pageable);

    // Queue: Urgent & High Priority
    @Query("SELECT r FROM TrustSafetyMisconductReportEntity r WHERE r.priority IN ('HIGH', 'URGENT') AND r.status NOT IN ('RESOLVED', 'CLOSED')")
    Page<TrustSafetyMisconductReportEntity> findUrgentQueue(Pageable pageable);

    // Queue: Under Review
    @Query("SELECT r FROM TrustSafetyMisconductReportEntity r WHERE r.status = 'UNDER_REVIEW'")
    Page<TrustSafetyMisconductReportEntity> findUnderReview(Pageable pageable);

    // Queue: Additional Info Requested
    @Query("SELECT r FROM TrustSafetyMisconductReportEntity r WHERE r.status = 'ADDITIONAL_INFO_REQUESTED'")
    Page<TrustSafetyMisconductReportEntity> findInfoRequested(Pageable pageable);

    // Queue: Closed
    @Query("SELECT r FROM TrustSafetyMisconductReportEntity r WHERE r.status IN ('RESOLVED', 'CLOSED')")
    Page<TrustSafetyMisconductReportEntity> findClosedQueue(Pageable pageable);

    // Metric counts
    long countByStatus(String status);

    long countByPriority(String priority);

    long countByReportType(String reportType);

    @Query("SELECT COUNT(r) FROM TrustSafetyMisconductReportEntity r WHERE r.priority IN ('HIGH', 'URGENT') AND r.status NOT IN ('RESOLVED', 'CLOSED')")
    long countUrgentActive();

    @Query("SELECT COUNT(r) FROM TrustSafetyMisconductReportEntity r WHERE r.status IN ('SUBMITTED', 'AWAITING_TRIAGE')")
    long countAwaitingTriage();
}

