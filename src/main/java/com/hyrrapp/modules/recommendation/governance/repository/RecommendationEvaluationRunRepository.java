package com.hyrrapp.modules.recommendation.governance.repository;

import com.hyrrapp.modules.recommendation.governance.entity.RecommendationEvaluationRunEntity;
import com.hyrrapp.modules.recommendation.governance.enums.EvaluationScope;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface RecommendationEvaluationRunRepository extends JpaRepository<RecommendationEvaluationRunEntity, Long> {

    Optional<RecommendationEvaluationRunEntity> findByEvaluationId(String evaluationId);

    Page<RecommendationEvaluationRunEntity> findByScope(EvaluationScope scope, Pageable pageable);

    Page<RecommendationEvaluationRunEntity> findByTenantId(Long tenantId, Pageable pageable);
}

