package com.hyrrapp.modules.support.trustsafety.repository;

import com.hyrrapp.modules.support.trustsafety.entity.TrustSafetyInvestigationEntity;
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
public interface TrustSafetyInvestigationRepository extends JpaRepository<TrustSafetyInvestigationEntity, Long> {

    Optional<TrustSafetyInvestigationEntity> findByInvestigationReference(String investigationReference);

    boolean existsByInvestigationReference(String investigationReference);

    @Query("SELECT COUNT(i) FROM TrustSafetyInvestigationEntity i WHERE i.status NOT IN ('CLOSED', 'RESOLVED')")
    long countOpenInvestigations();

    @Query("SELECT COUNT(i) FROM TrustSafetyInvestigationEntity i WHERE i.severity = 'CRITICAL' AND i.status NOT IN ('CLOSED', 'RESOLVED')")
    long countCriticalInvestigations();

    @Query("SELECT COUNT(i) FROM TrustSafetyInvestigationEntity i WHERE i.dueDate < :now AND i.status NOT IN ('CLOSED', 'RESOLVED')")
    long countOverdueInvestigations(@Param("now") LocalDateTime now);

    @Query("SELECT COUNT(i) FROM TrustSafetyInvestigationEntity i WHERE i.status = 'AWAITING_INTERNAL_REVIEW'")
    long countAwaitingReviewInvestigations();

    @Query("SELECT COUNT(i) FROM TrustSafetyInvestigationEntity i WHERE i.escalated = true AND i.status NOT IN ('CLOSED', 'RESOLVED')")
    long countEscalatedInvestigations();

    @Query("SELECT COUNT(i) FROM TrustSafetyInvestigationEntity i WHERE i.status = 'CLOSED'")
    long countClosedInvestigations();

    @Query("SELECT COUNT(i) FROM TrustSafetyInvestigationEntity i WHERE i.assignedInvestigatorId = :investigatorId AND i.status NOT IN ('CLOSED', 'RESOLVED')")
    long countMyAssignedInvestigations(@Param("investigatorId") String investigatorId);

    // Queue query methods
    @Query("SELECT i FROM TrustSafetyInvestigationEntity i WHERE i.assignedInvestigatorId IS NULL AND i.status NOT IN ('CLOSED', 'RESOLVED')")
    Page<TrustSafetyInvestigationEntity> findUnassigned(Pageable pageable);

    @Query("SELECT i FROM TrustSafetyInvestigationEntity i WHERE i.assignedInvestigatorId = :investigatorId AND i.status NOT IN ('CLOSED', 'RESOLVED')")
    Page<TrustSafetyInvestigationEntity> findMyAssignments(@Param("investigatorId") String investigatorId, Pageable pageable);

    @Query("SELECT i FROM TrustSafetyInvestigationEntity i WHERE i.assignedTeamId = :teamId AND i.status NOT IN ('CLOSED', 'RESOLVED')")
    Page<TrustSafetyInvestigationEntity> findTeamInvestigations(@Param("teamId") String teamId, Pageable pageable);

    @Query("SELECT i FROM TrustSafetyInvestigationEntity i WHERE i.status = 'AWAITING_INTERNAL_REVIEW'")
    Page<TrustSafetyInvestigationEntity> findAwaitingReview(Pageable pageable);

    @Query("SELECT i FROM TrustSafetyInvestigationEntity i WHERE i.escalated = true AND i.status NOT IN ('CLOSED', 'RESOLVED')")
    Page<TrustSafetyInvestigationEntity> findEscalated(Pageable pageable);

    @Query("SELECT i FROM TrustSafetyInvestigationEntity i WHERE i.dueDate < :now AND i.status NOT IN ('CLOSED', 'RESOLVED')")
    Page<TrustSafetyInvestigationEntity> findOverdue(@Param("now") LocalDateTime now, Pageable pageable);

    @Query("SELECT i FROM TrustSafetyInvestigationEntity i WHERE i.status = 'REOPENED'")
    Page<TrustSafetyInvestigationEntity> findReopened(Pageable pageable);

    // Filtered searches
    @Query("SELECT i FROM TrustSafetyInvestigationEntity i WHERE " +
           "(:status IS NULL OR i.status = :status) AND " +
           "(:severity IS NULL OR i.severity = :severity) AND " +
           "(:category IS NULL OR i.category = :category) AND " +
           "(:assignedInvestigatorId IS NULL OR i.assignedInvestigatorId = :assignedInvestigatorId) AND " +
           "(:query IS NULL OR LOWER(i.title) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(i.investigationReference) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(i.initialSummary) LIKE LOWER(CONCAT('%', :query, '%')))")
    Page<TrustSafetyInvestigationEntity> searchInvestigations(
            @Param("status") String status,
            @Param("severity") String severity,
            @Param("category") String category,
            @Param("assignedInvestigatorId") String assignedInvestigatorId,
            @Param("query") String query,
            Pageable pageable
    );

    List<TrustSafetyInvestigationEntity> findTop10ByOrderByUpdatedAtDesc();
}

