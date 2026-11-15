package com.hyrrapp.modules.support.quality.repository;

import com.hyrrapp.modules.support.quality.entity.QualityReviewDisputeEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface QualityReviewDisputeRepository extends JpaRepository<QualityReviewDisputeEntity, Long> {

    Optional<QualityReviewDisputeEntity> findByDisputeId(String disputeId);

    List<QualityReviewDisputeEntity> findByReviewId(String reviewId);

    @Query("SELECT d FROM QualityReviewDisputeEntity d WHERE " +
           "(:status IS NULL OR :status = 'ALL' OR d.status = :status) AND " +
           "(:agentId IS NULL OR d.disputingAgentId = :agentId) " +
           "ORDER BY d.submittedAt DESC")
    Page<QualityReviewDisputeEntity> searchDisputes(
            @Param("status") String status,
            @Param("agentId") Long agentId,
            Pageable pageable
    );

    long countByStatus(String status);
}

