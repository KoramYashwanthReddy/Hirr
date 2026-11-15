package com.hyrrapp.modules.support.incident.review.repository;

import com.hyrrapp.modules.support.incident.review.entity.PostIncidentReviewEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PostIncidentReviewRepository extends JpaRepository<PostIncidentReviewEntity, Long> {

    Optional<PostIncidentReviewEntity> findByReviewReference(String reviewReference);

    Optional<PostIncidentReviewEntity> findByIncidentId(Long incidentId);

    Optional<PostIncidentReviewEntity> findByIncidentReference(String incidentReference);

    boolean existsByIncidentId(Long incidentId);

    List<PostIncidentReviewEntity> findByStatus(String status);

    List<PostIncidentReviewEntity> findByReviewLeadUserId(String reviewLeadUserId);

    long countByStatus(String status);

    @Query("SELECT COUNT(r) FROM PostIncidentReviewEntity r WHERE r.status NOT IN ('COMPLETED', 'CANCELLED')")
    long countActiveReviews();

    @Query("SELECT r.status, COUNT(r) FROM PostIncidentReviewEntity r GROUP BY r.status")
    List<Object[]> countReviewsByStatusGrouped();

    @Query("SELECT r FROM PostIncidentReviewEntity r WHERE " +
           "(:incidentId IS NULL OR r.incidentId = :incidentId) AND " +
           "(:status IS NULL OR r.status = :status) AND " +
           "(:severity IS NULL OR r.severitySnapshot = :severity) AND " +
           "(:leadId IS NULL OR r.reviewLeadUserId = :leadId) AND " +
           "(:rootCauseStatus IS NULL OR r.rootCauseStatus = :rootCauseStatus) AND " +
           "(:query IS NULL OR LOWER(r.title) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(r.reviewReference) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(r.incidentReference) LIKE LOWER(CONCAT('%', :query, '%')))")
    Page<PostIncidentReviewEntity> searchReviews(
            @Param("incidentId") Long incidentId,
            @Param("status") String status,
            @Param("severity") String severity,
            @Param("leadId") String leadId,
            @Param("rootCauseStatus") String rootCauseStatus,
            @Param("query") String query,
            Pageable pageable
    );
}
