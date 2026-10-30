package com.hyrrapp.modules.application.repository;

import com.hyrrapp.modules.application.entity.CandidateEvaluation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CandidateEvaluationRepository extends JpaRepository<CandidateEvaluation, Long> {

    List<CandidateEvaluation> findByApplicationIdOrderByCreatedAtDesc(Long applicationId);
    List<CandidateEvaluation> findByApplicationIdInOrderByCreatedAtDesc(java.util.Collection<Long> applicationIds);

    List<CandidateEvaluation> findByReviewerIdOrderByCreatedAtDesc(Long reviewerId);

    List<CandidateEvaluation> findByApplicationIdAndStage(Long applicationId, String stage);

    long countByApplicationId(Long applicationId);
}
