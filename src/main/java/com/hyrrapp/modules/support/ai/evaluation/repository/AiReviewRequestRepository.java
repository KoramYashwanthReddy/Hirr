package com.hyrrapp.modules.support.ai.evaluation.repository;

import com.hyrrapp.modules.support.ai.evaluation.entity.AiReviewRequestEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AiReviewRequestRepository extends JpaRepository<AiReviewRequestEntity, Long> {

    Optional<AiReviewRequestEntity> findByReviewId(String reviewId);

    Optional<AiReviewRequestEntity> findByEvaluationId(String evaluationId);

    List<AiReviewRequestEntity> findByStatusOrderByCreatedAtDesc(String status);

    List<AiReviewRequestEntity> findByTicketReferenceOrderByCreatedAtDesc(String ticketReference);

    List<AiReviewRequestEntity> findByAssignedReviewerIdAndStatusOrderByCreatedAtDesc(String reviewerId, String status);

    List<AiReviewRequestEntity> findTop50ByOrderByCreatedAtDesc();

    long countByStatus(String status);
}

