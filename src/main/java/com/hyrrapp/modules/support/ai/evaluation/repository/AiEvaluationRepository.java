package com.hyrrapp.modules.support.ai.evaluation.repository;

import com.hyrrapp.modules.support.ai.evaluation.entity.AiEvaluationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AiEvaluationRepository extends JpaRepository<AiEvaluationEntity, Long> {

    Optional<AiEvaluationEntity> findByEvaluationId(String evaluationId);

    List<AiEvaluationEntity> findByTicketReferenceOrderByCreatedAtDesc(String ticketReference);

    List<AiEvaluationEntity> findByOperationTypeOrderByCreatedAtDesc(String operationType);

    List<AiEvaluationEntity> findByDispositionOrderByCreatedAtDesc(String disposition);

    List<AiEvaluationEntity> findTop20ByOrderByCreatedAtDesc();

    long countByDisposition(String disposition);

    long countByFallbackApplied(boolean fallbackApplied);

    long countByRequiresHumanReview(boolean requiresHumanReview);
}

