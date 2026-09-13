package com.hyrrapp.modules.interview.repository;

import com.hyrrapp.modules.interview.entity.InterviewStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface InterviewStatusHistoryRepository extends JpaRepository<InterviewStatusHistory, Long> {

    List<InterviewStatusHistory> findByInterviewIdOrderByChangedAtAsc(Long interviewId);

    List<InterviewStatusHistory> findByInterviewApplicationUserIdOrderByChangedAtDesc(Long userId, org.springframework.data.domain.Pageable pageable);
}
