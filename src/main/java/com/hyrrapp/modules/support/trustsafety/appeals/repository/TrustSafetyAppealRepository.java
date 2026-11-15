package com.hyrrapp.modules.support.trustsafety.appeals.repository;

import com.hyrrapp.modules.support.trustsafety.appeals.entity.TrustSafetyAppealEntity;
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
public interface TrustSafetyAppealRepository extends JpaRepository<TrustSafetyAppealEntity, Long> {

    Optional<TrustSafetyAppealEntity> findByAppealReference(String appealReference);

    List<TrustSafetyAppealEntity> findByEnforcementActionId(Long enforcementActionId);

    List<TrustSafetyAppealEntity> findByAppellantUserId(Long appellantUserId);

    Page<TrustSafetyAppealEntity> findByAppellantUserId(Long appellantUserId, Pageable pageable);

    List<TrustSafetyAppealEntity> findByInvestigationId(Long investigationId);

    Page<TrustSafetyAppealEntity> findByStatus(String status, Pageable pageable);

    Page<TrustSafetyAppealEntity> findByAssignedReviewerId(String assignedReviewerId, Pageable pageable);

    @Query("SELECT a FROM TrustSafetyAppealEntity a WHERE " +
           "(:status IS NULL OR a.status = :status) AND " +
           "(:category IS NULL OR a.appealCategory = :category) AND " +
           "(:reviewerId IS NULL OR a.assignedReviewerId = :reviewerId)")
    Page<TrustSafetyAppealEntity> searchAppeals(
            @Param("status") String status,
            @Param("category") String category,
            @Param("reviewerId") String reviewerId,
            Pageable pageable
    );

    @Query("SELECT COUNT(a) FROM TrustSafetyAppealEntity a WHERE a.enforcementActionId = :enforcementActionId AND a.status NOT IN ('UPHELD', 'OVERTURNED', 'CLOSED_WITHOUT_DECISION', 'WITHDRAWN')")
    long countActiveAppealsForEnforcement(@Param("enforcementActionId") Long enforcementActionId);

    long countByStatus(String status);

    @Query("SELECT COUNT(a) FROM TrustSafetyAppealEntity a WHERE a.status IN ('SUBMITTED', 'AWAITING_REVIEW', 'UNDER_REVIEW', 'AWAITING_ADDITIONAL_INFO')")
    long countPendingAppeals();

    @Query("SELECT COUNT(a) FROM TrustSafetyAppealEntity a WHERE a.finalOutcome = :outcome")
    long countByFinalOutcome(@Param("outcome") String outcome);

    @Query("SELECT COUNT(a) FROM TrustSafetyAppealEntity a WHERE a.finalOutcome IN ('UPHELD', 'PARTIALLY_UPHELD', 'OVERTURNED')")
    long countSubstantiveDecisions();

    @Query("SELECT a FROM TrustSafetyAppealEntity a WHERE a.createdAt >= :startDate AND a.createdAt <= :endDate")
    List<TrustSafetyAppealEntity> findByDateRange(@Param("startDate") LocalDateTime startDate, @Param("endDate") LocalDateTime endDate);
}

