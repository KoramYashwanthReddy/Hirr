package com.hyrrapp.modules.interview.repository;

import com.hyrrapp.modules.interview.entity.InterviewEvaluation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InterviewEvaluationRepository extends JpaRepository<InterviewEvaluation, Long> {

    List<InterviewEvaluation> findByInterviewId(Long interviewId);

    List<InterviewEvaluation> findByInterviewIdAndStatus(Long interviewId, com.hyrrapp.modules.evaluation.entity.EvaluationStatus status);

    List<InterviewEvaluation> findByInterviewerId(Long interviewerId);

    Optional<InterviewEvaluation> findByInterviewIdAndInterviewerId(Long interviewId, Long interviewerId);

    boolean existsByInterviewIdAndInterviewerId(Long interviewId, Long interviewerId);

    @Query("SELECT AVG(e.overallScore) FROM InterviewEvaluation e")
    Double findAverageOverallScore();

    List<InterviewEvaluation> findByInterviewIdIn(java.util.Collection<Long> interviewIds);

    List<InterviewEvaluation> findByCompanyId(Long companyId);

    long countByCompanyId(Long companyId);
}
