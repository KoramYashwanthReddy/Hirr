package com.hyrrapp.modules.candidate.interviewprep.repository;

import com.hyrrapp.modules.candidate.interviewprep.entity.CandidateInterviewPrepPlan;
import com.hyrrapp.modules.candidate.interviewprep.entity.PrepPlanStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CandidateInterviewPrepPlanRepository extends JpaRepository<CandidateInterviewPrepPlan, Long> {

    List<CandidateInterviewPrepPlan> findByCandidateUserIdOrderByCreatedAtDesc(Long candidateUserId);

    Page<CandidateInterviewPrepPlan> findByCandidateUserId(Long candidateUserId, Pageable pageable);

    Page<CandidateInterviewPrepPlan> findByCandidateUserIdAndStatus(Long candidateUserId, PrepPlanStatus status, Pageable pageable);

    Optional<CandidateInterviewPrepPlan> findByIdAndCandidateUserId(Long id, Long candidateUserId);

    List<CandidateInterviewPrepPlan> findByCandidateUserIdAndInterviewId(Long candidateUserId, Long interviewId);

    List<CandidateInterviewPrepPlan> findByCandidateUserIdAndJobApplicationId(Long candidateUserId, Long jobApplicationId);

    @Query("SELECT COUNT(p) FROM CandidateInterviewPrepPlan p WHERE p.candidateUser.id = :userId AND p.status IN ('NOT_STARTED', 'IN_PROGRESS')")
    long countActivePlans(@Param("userId") Long userId);

    @Query("SELECT COUNT(p) FROM CandidateInterviewPrepPlan p WHERE p.candidateUser.id = :userId AND p.status = 'COMPLETED'")
    long countCompletedPlans(@Param("userId") Long userId);

    @Query("SELECT p FROM CandidateInterviewPrepPlan p WHERE p.candidateUser.id = :userId ORDER BY p.updatedAt DESC")
    List<CandidateInterviewPrepPlan> findRecentPlans(@Param("userId") Long userId, Pageable pageable);
}

