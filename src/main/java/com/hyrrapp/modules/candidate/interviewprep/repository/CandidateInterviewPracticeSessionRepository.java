package com.hyrrapp.modules.candidate.interviewprep.repository;

import com.hyrrapp.modules.candidate.interviewprep.entity.CandidateInterviewPracticeSession;
import com.hyrrapp.modules.candidate.interviewprep.entity.PracticeCategory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CandidateInterviewPracticeSessionRepository extends JpaRepository<CandidateInterviewPracticeSession, Long> {

    List<CandidateInterviewPracticeSession> findByCandidateUserIdOrderBySessionDateDesc(Long candidateUserId);

    Page<CandidateInterviewPracticeSession> findByCandidateUserId(Long candidateUserId, Pageable pageable);

    Page<CandidateInterviewPracticeSession> findByCandidateUserIdAndPracticeCategory(Long candidateUserId, PracticeCategory practiceCategory, Pageable pageable);

    Optional<CandidateInterviewPracticeSession> findByIdAndCandidateUserId(Long id, Long candidateUserId);

    List<CandidateInterviewPracticeSession> findByCandidateUserIdAndPlanIdOrderBySessionDateDesc(Long candidateUserId, Long planId);

    @Query("SELECT COUNT(s) FROM CandidateInterviewPracticeSession s WHERE s.candidateUser.id = :userId")
    long countSessionsByCandidate(@Param("userId") Long userId);

    @Query("SELECT COALESCE(SUM(s.durationMinutes), 0) FROM CandidateInterviewPracticeSession s WHERE s.candidateUser.id = :userId")
    long sumPracticeDurationMinutesByCandidate(@Param("userId") Long userId);

    @Query("SELECT s.practiceCategory, COUNT(s), COALESCE(SUM(s.durationMinutes), 0) FROM CandidateInterviewPracticeSession s WHERE s.candidateUser.id = :userId GROUP BY s.practiceCategory")
    List<Object[]> aggregateSessionsByCategory(@Param("userId") Long userId);
}

