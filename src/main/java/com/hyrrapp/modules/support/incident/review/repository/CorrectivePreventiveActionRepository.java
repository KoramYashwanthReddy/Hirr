package com.hyrrapp.modules.support.incident.review.repository;

import com.hyrrapp.modules.support.incident.review.entity.CorrectivePreventiveActionEntity;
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
public interface CorrectivePreventiveActionRepository extends JpaRepository<CorrectivePreventiveActionEntity, Long> {

    Optional<CorrectivePreventiveActionEntity> findByActionReference(String actionReference);

    List<CorrectivePreventiveActionEntity> findByReviewId(Long reviewId);

    List<CorrectivePreventiveActionEntity> findByReviewIdOrderByCreatedAtAsc(Long reviewId);

    List<CorrectivePreventiveActionEntity> findByFindingId(Long findingId);

    List<CorrectivePreventiveActionEntity> findByOwnerUserId(String ownerUserId);

    List<CorrectivePreventiveActionEntity> findByStatus(String status);

    long countByStatus(String status);

    long countByReviewId(Long reviewId);

    long countByReviewIdAndIsMandatoryForReviewClosureTrue(Long reviewId);

    long countByReviewIdAndStatusNotIn(Long reviewId, List<String> terminalStatuses);

    @Query("SELECT COUNT(a) FROM CorrectivePreventiveActionEntity a WHERE a.status NOT IN ('VERIFIED_EFFECTIVE', 'VERIFIED', 'CLOSED', 'CANCELLED')")
    long countOpenActions();

    @Query("SELECT COUNT(a) FROM CorrectivePreventiveActionEntity a WHERE a.reviewId = :reviewId AND a.status NOT IN ('VERIFIED_EFFECTIVE', 'VERIFIED', 'CLOSED', 'CANCELLED')")
    long countOpenActionsForReview(@Param("reviewId") Long reviewId);

    @Query("SELECT COUNT(a) FROM CorrectivePreventiveActionEntity a WHERE a.reviewId = :reviewId AND a.isMandatoryForReviewClosure = true AND a.status NOT IN ('VERIFIED_EFFECTIVE', 'VERIFIED', 'CLOSED')")
    long countUnverifiedMandatoryActionsForReview(@Param("reviewId") Long reviewId);

    @Query("SELECT COUNT(a) FROM CorrectivePreventiveActionEntity a WHERE a.dueDate < :now AND a.status NOT IN ('VERIFIED_EFFECTIVE', 'VERIFIED', 'CLOSED', 'CANCELLED')")
    long countOverdueActions(@Param("now") LocalDateTime now);

    @Query("SELECT a FROM CorrectivePreventiveActionEntity a WHERE a.dueDate < :now AND a.status NOT IN ('VERIFIED_EFFECTIVE', 'VERIFIED', 'CLOSED', 'CANCELLED') ORDER BY a.dueDate ASC")
    List<CorrectivePreventiveActionEntity> findOverdueActions(@Param("now") LocalDateTime now);

    @Query("SELECT a.status, COUNT(a) FROM CorrectivePreventiveActionEntity a GROUP BY a.status")
    List<Object[]> countActionsByStatusGrouped();

    @Query("SELECT a.actionCategory, COUNT(a) FROM CorrectivePreventiveActionEntity a GROUP BY a.actionCategory")
    List<Object[]> countActionsByTypeGrouped();

    @Query("SELECT a FROM CorrectivePreventiveActionEntity a WHERE " +
           "(:reviewId IS NULL OR a.reviewId = :reviewId) AND " +
           "(:status IS NULL OR a.status = :status) AND " +
           "(:category IS NULL OR a.actionCategory = :category) AND " +
           "(:priority IS NULL OR a.priority = :priority) AND " +
           "(:ownerId IS NULL OR a.ownerUserId = :ownerId) AND " +
           "(:isOverdue IS NULL OR (:isOverdue = true AND a.dueDate < :now AND a.status NOT IN ('VERIFIED_EFFECTIVE', 'VERIFIED', 'CLOSED', 'CANCELLED')) OR (:isOverdue = false AND (a.dueDate >= :now OR a.status IN ('VERIFIED_EFFECTIVE', 'VERIFIED', 'CLOSED', 'CANCELLED')))) AND " +
           "(:query IS NULL OR LOWER(a.title) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(a.actionReference) LIKE LOWER(CONCAT('%', :query, '%')))")
    Page<CorrectivePreventiveActionEntity> searchActions(
            @Param("reviewId") Long reviewId,
            @Param("status") String status,
            @Param("category") String category,
            @Param("priority") String priority,
            @Param("ownerId") String ownerId,
            @Param("isOverdue") Boolean isOverdue,
            @Param("now") LocalDateTime now,
            @Param("query") String query,
            Pageable pageable
    );
}
