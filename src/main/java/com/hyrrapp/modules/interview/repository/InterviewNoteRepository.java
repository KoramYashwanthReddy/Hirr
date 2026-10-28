package com.hyrrapp.modules.interview.repository;

import com.hyrrapp.modules.interview.entity.InterviewNote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface InterviewNoteRepository extends JpaRepository<InterviewNote, Long> {

    List<InterviewNote> findByInterviewIdOrderByCreatedAtDesc(Long interviewId);

    List<InterviewNote> findByInterviewIdAndAuthorIdOrderByCreatedAtDesc(Long interviewId, Long authorId);
}
