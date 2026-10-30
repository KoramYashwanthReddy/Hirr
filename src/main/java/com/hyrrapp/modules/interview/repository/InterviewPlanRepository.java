package com.hyrrapp.modules.interview.repository;

import com.hyrrapp.modules.interview.entity.InterviewPlan;
import com.hyrrapp.modules.interview.enums.InterviewPlanStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InterviewPlanRepository extends JpaRepository<InterviewPlan, Long> {

    List<InterviewPlan> findByCompanyId(Long companyId);

    List<InterviewPlan> findByCompanyIdAndJobId(Long companyId, Long jobId);

    List<InterviewPlan> findByCompanyIdAndStatus(Long companyId, InterviewPlanStatus status);

    Optional<InterviewPlan> findByIdAndCompanyId(Long id, Long companyId);

    Optional<InterviewPlan> findFirstByJobIdAndStatus(Long jobId, InterviewPlanStatus status);
}

