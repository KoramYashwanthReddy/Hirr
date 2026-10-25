package com.hyrrapp.interview.repository;

import com.hyrrapp.interview.entity.InterviewStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface InterviewStatusHistoryRepository extends JpaRepository<InterviewStatusHistory, Long> {

    List<InterviewStatusHistory> findByInterviewIdOrderByChangedAtAsc(Long interviewId);
}
