package com.hyrrapp.modules.evaluation.repository;

import com.hyrrapp.modules.evaluation.entity.EvaluationRevisionHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EvaluationRevisionHistoryRepository extends JpaRepository<EvaluationRevisionHistory, Long> {

    List<EvaluationRevisionHistory> findByEvaluationIdOrderByVersionDesc(Long evaluationId);

    List<EvaluationRevisionHistory> findByInterviewIdOrderBySupersededAtDesc(Long interviewId);
}

