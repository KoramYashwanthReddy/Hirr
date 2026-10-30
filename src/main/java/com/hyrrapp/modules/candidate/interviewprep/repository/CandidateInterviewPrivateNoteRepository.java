package com.hyrrapp.modules.candidate.interviewprep.repository;

import com.hyrrapp.modules.candidate.interviewprep.entity.CandidateInterviewPrivateNote;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CandidateInterviewPrivateNoteRepository extends JpaRepository<CandidateInterviewPrivateNote, Long> {

    List<CandidateInterviewPrivateNote> findByCandidateUserIdOrderByUpdatedAtDesc(Long candidateUserId);

    Page<CandidateInterviewPrivateNote> findByCandidateUserId(Long candidateUserId, Pageable pageable);

    Optional<CandidateInterviewPrivateNote> findByIdAndCandidateUserId(Long id, Long candidateUserId);

    List<CandidateInterviewPrivateNote> findByCandidateUserIdAndPlanIdOrderByUpdatedAtDesc(Long candidateUserId, Long planId);

    List<CandidateInterviewPrivateNote> findByCandidateUserIdAndInterviewIdOrderByUpdatedAtDesc(Long candidateUserId, Long interviewId);

    List<CandidateInterviewPrivateNote> findByCandidateUserIdAndJobApplicationIdOrderByUpdatedAtDesc(Long candidateUserId, Long jobApplicationId);
}

