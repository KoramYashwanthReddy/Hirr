package com.hyrrapp.modules.interview.repository;

import com.hyrrapp.modules.interview.entity.InterviewAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InterviewAssignmentRepository extends JpaRepository<InterviewAssignment, Long> {

    List<InterviewAssignment> findByInterviewId(Long interviewId);

    List<InterviewAssignment> findByInterviewIdAndCompanyId(Long interviewId, Long companyId);

    List<InterviewAssignment> findByInterviewerId(Long interviewerId);

    List<InterviewAssignment> findByInterviewerIdAndCompanyId(Long interviewerId, Long companyId);

    Optional<InterviewAssignment> findByInterviewIdAndInterviewerId(Long interviewId, Long interviewerId);

    boolean existsByInterviewIdAndInterviewerId(Long interviewId, Long interviewerId);

    Optional<InterviewAssignment> findByIdAndCompanyId(Long id, Long companyId);

    Optional<InterviewAssignment> findByIdAndInterviewIdAndCompanyId(Long id, Long interviewId, Long companyId);
}
