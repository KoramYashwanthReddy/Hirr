package com.hyrrapp.modules.recommendation.governance.repository;

import com.hyrrapp.modules.recommendation.governance.entity.RecommendationFairnessAssessmentEntity;
import com.hyrrapp.modules.recommendation.governance.enums.OperationalGroupDimension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RecommendationFairnessAssessmentRepository extends JpaRepository<RecommendationFairnessAssessmentEntity, Long> {

    Optional<RecommendationFairnessAssessmentEntity> findByAssessmentId(String assessmentId);

    Page<RecommendationFairnessAssessmentEntity> findByOperationalGroupDimension(
            OperationalGroupDimension dimension,
            Pageable pageable
    );

    List<RecommendationFairnessAssessmentEntity> findByEvaluationRunId(String evaluationRunId);

    Page<RecommendationFairnessAssessmentEntity> findByCompanyId(Long companyId, Pageable pageable);
}

