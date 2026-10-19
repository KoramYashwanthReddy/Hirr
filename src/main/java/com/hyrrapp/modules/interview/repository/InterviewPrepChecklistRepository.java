package com.hyrrapp.modules.interview.repository;

import com.hyrrapp.modules.interview.entity.InterviewPrepChecklist;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InterviewPrepChecklistRepository extends JpaRepository<InterviewPrepChecklist, Long> {

    Optional<InterviewPrepChecklist> findByInterviewIdAndInterviewerId(Long interviewId, Long interviewerId);

    List<InterviewPrepChecklist> findByInterviewerId(Long interviewerId);

    List<InterviewPrepChecklist> findByInterviewId(Long interviewId);

    boolean existsByInterviewIdAndInterviewerId(Long interviewId, Long interviewerId);

    boolean existsByInterviewIdAndInterviewerIdAndCompletedTrue(Long interviewId, Long interviewerId);
}
