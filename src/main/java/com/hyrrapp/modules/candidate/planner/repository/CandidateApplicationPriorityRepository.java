package com.hyrrapp.modules.candidate.planner.repository;

import com.hyrrapp.modules.candidate.planner.entity.ApplicationPriorityLevel;
import com.hyrrapp.modules.candidate.planner.entity.CandidateApplicationPriority;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CandidateApplicationPriorityRepository extends JpaRepository<CandidateApplicationPriority, Long> {

    Optional<CandidateApplicationPriority> findByUserIdAndApplicationId(Long userId, Long applicationId);

    List<CandidateApplicationPriority> findByUserId(Long userId);

    List<CandidateApplicationPriority> findByUserIdAndPriority(Long userId, ApplicationPriorityLevel priority);

    long countByUserIdAndPriority(Long userId, ApplicationPriorityLevel priority);

    void deleteByUserIdAndApplicationId(Long userId, Long applicationId);
}

