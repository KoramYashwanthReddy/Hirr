package com.hyrrapp.modules.recruitment.repository;

import com.hyrrapp.modules.recruitment.entity.JobScreeningCriteria;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface JobScreeningCriteriaRepository extends JpaRepository<JobScreeningCriteria, Long> {

    Optional<JobScreeningCriteria> findByJobIdAndIsActiveTrue(Long jobId);

    Optional<JobScreeningCriteria> findByJobIdAndVersion(Long jobId, Integer version);

    List<JobScreeningCriteria> findByJobIdOrderByVersionDesc(Long jobId);

    List<JobScreeningCriteria> findByCompanyId(Long companyId);

    Optional<JobScreeningCriteria> findTopByJobIdOrderByVersionDesc(Long jobId);
}
