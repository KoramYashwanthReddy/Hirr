package com.hyrrapp.modules.interview.repository;

import com.hyrrapp.modules.interview.entity.InterviewPlanRound;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InterviewPlanRoundRepository extends JpaRepository<InterviewPlanRound, Long> {

    List<InterviewPlanRound> findByPlanIdOrderBySequenceOrderAsc(Long planId);

    Optional<InterviewPlanRound> findByIdAndPlanId(Long id, Long planId);

    void deleteByPlanId(Long planId);
}

