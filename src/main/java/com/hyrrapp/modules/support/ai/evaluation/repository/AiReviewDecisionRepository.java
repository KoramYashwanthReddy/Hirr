package com.hyrrapp.modules.support.ai.evaluation.repository;

import com.hyrrapp.modules.support.ai.evaluation.entity.AiReviewDecisionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AiReviewDecisionRepository extends JpaRepository<AiReviewDecisionEntity, Long> {

    Optional<AiReviewDecisionEntity> findByDecisionId(String decisionId);

    List<AiReviewDecisionEntity> findByReviewIdOrderByCreatedAtDesc(String reviewId);

    long countByDecision(String decision);
}

