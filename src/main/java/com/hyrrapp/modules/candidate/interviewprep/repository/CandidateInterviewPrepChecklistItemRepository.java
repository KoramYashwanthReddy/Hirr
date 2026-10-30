package com.hyrrapp.modules.candidate.interviewprep.repository;

import com.hyrrapp.modules.candidate.interviewprep.entity.CandidateInterviewPrepChecklistItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CandidateInterviewPrepChecklistItemRepository extends JpaRepository<CandidateInterviewPrepChecklistItem, Long> {

    List<CandidateInterviewPrepChecklistItem> findByPlanIdOrderByDisplayOrderAscIdAsc(Long planId);

    Optional<CandidateInterviewPrepChecklistItem> findByIdAndCandidateUserId(Long id, Long candidateUserId);

    @Query("SELECT COUNT(c) FROM CandidateInterviewPrepChecklistItem c WHERE c.candidateUser.id = :userId AND c.completed = true")
    long countCompletedItems(@Param("userId") Long userId);

    @Query("SELECT COUNT(c) FROM CandidateInterviewPrepChecklistItem c WHERE c.candidateUser.id = :userId AND c.completed = false")
    long countPendingItems(@Param("userId") Long userId);

    @Query("SELECT COUNT(c) FROM CandidateInterviewPrepChecklistItem c WHERE c.plan.id = :planId")
    long countByPlanId(@Param("planId") Long planId);

    @Query("SELECT COUNT(c) FROM CandidateInterviewPrepChecklistItem c WHERE c.plan.id = :planId AND c.completed = true")
    long countCompletedByPlanId(@Param("planId") Long planId);
}

