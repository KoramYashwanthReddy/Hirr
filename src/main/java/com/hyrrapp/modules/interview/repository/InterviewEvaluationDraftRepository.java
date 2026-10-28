package com.hyrrapp.modules.interview.repository;

import com.hyrrapp.modules.interview.entity.InterviewEvaluationDraft;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface InterviewEvaluationDraftRepository extends JpaRepository<InterviewEvaluationDraft, Long> {

    Optional<InterviewEvaluationDraft> findByInterviewIdAndInterviewerId(Long interviewId, Long interviewerId);

    void deleteByInterviewIdAndInterviewerId(Long interviewId, Long interviewerId);

    boolean existsByInterviewIdAndInterviewerId(Long interviewId, Long interviewerId);
}
