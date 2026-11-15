package com.hyrrapp.modules.support.quality.repository;

import com.hyrrapp.modules.support.quality.entity.QualityReviewEntity;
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
public interface QualityReviewRepository extends JpaRepository<QualityReviewEntity, Long> {

    Optional<QualityReviewEntity> findByReviewId(String reviewId);

    boolean existsByTicketReferenceAndStatusNotIn(String ticketReference, List<String> excludedStatuses);

    List<QualityReviewEntity> findByTicketReferenceOrderByCreatedAtDesc(String ticketReference);

    @Query("SELECT r FROM QualityReviewEntity r WHERE " +
           "(:query IS NULL OR :query = '' OR LOWER(r.ticketReference) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(r.agentName) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(r.reviewerName) LIKE LOWER(CONCAT('%', :query, '%'))) AND " +
           "(:status IS NULL OR :status = 'ALL' OR r.status = :status) AND " +
           "(:agentId IS NULL OR r.agentId = :agentId) AND " +
           "(:reviewerId IS NULL OR r.reviewerId = :reviewerId) AND " +
           "(:accuracy IS NULL OR :accuracy = 'ALL' OR r.resolutionAccuracy = :accuracy) AND " +
           "(:companyId IS NULL OR r.companyId = :companyId)")
    Page<QualityReviewEntity> searchReviews(
            @Param("query") String query,
            @Param("status") String status,
            @Param("agentId") Long agentId,
            @Param("reviewerId") Long reviewerId,
            @Param("accuracy") String accuracy,
            @Param("companyId") Long companyId,
            Pageable pageable
    );

    @Query("SELECT r FROM QualityReviewEntity r WHERE " +
           "r.agentId = :agentId AND " +
           "r.status IN ('APPROVED', 'SUBMITTED') AND " +
           "r.submittedAt >= :startDate AND r.submittedAt <= :endDate " +
           "ORDER BY r.submittedAt DESC")
    List<QualityReviewEntity> findEligibleReviewsForAgentScorecard(
            @Param("agentId") Long agentId,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate
    );

    long countByStatus(String status);

    long countByCriticalFailureTrue();

    @Query("SELECT AVG(r.finalScore) FROM QualityReviewEntity r WHERE r.status = 'APPROVED' AND r.finalScore IS NOT NULL")
    Double getAverageApprovedScore();

    @Query("SELECT r.resolutionAccuracy, COUNT(r) FROM QualityReviewEntity r WHERE r.status IN ('APPROVED', 'SUBMITTED') GROUP BY r.resolutionAccuracy")
    List<Object[]> getAccuracyDistribution();
}

