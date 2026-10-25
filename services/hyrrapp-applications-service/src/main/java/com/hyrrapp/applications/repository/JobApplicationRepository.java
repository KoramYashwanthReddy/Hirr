package com.hyrrapp.applications.repository;

import com.hyrrapp.applications.model.ApplicationStatus;
import com.hyrrapp.applications.model.JobApplication;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.Optional;

@Repository
public interface JobApplicationRepository extends JpaRepository<JobApplication, Long> {

    Page<JobApplication> findByUserId(Long userId, Pageable pageable);

    Optional<JobApplication> findByIdAndUserId(Long id, Long userId);

    Page<JobApplication> findByJobId(Long jobId, Pageable pageable);

    Page<JobApplication> findByJobIdAndStatus(Long jobId, ApplicationStatus status, Pageable pageable);

    Page<JobApplication> findByCompanyId(Long companyId, Pageable pageable);

    Page<JobApplication> findByCompanyIdAndStatus(Long companyId, ApplicationStatus status, Pageable pageable);

    boolean existsByJobIdAndUserIdAndStatusNotIn(Long jobId, Long userId, Collection<ApplicationStatus> excludedStatuses);

    long countByJobId(Long jobId);

    long countByCompanyId(Long companyId);

    long countByCompanyIdAndStatus(Long companyId, ApplicationStatus status);
}
