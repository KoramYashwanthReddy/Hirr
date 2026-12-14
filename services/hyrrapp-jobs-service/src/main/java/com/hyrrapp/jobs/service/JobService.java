package com.hyrrapp.jobs.service;

import com.hyrrapp.jobs.dto.*;
import com.hyrrapp.jobs.model.JobAuditEvent;
import com.hyrrapp.jobs.model.JobPostingStatus;
import com.hyrrapp.jobs.security.JobsPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.time.Instant;

public interface JobService {

    JobDto createJob(Long companyId, CreateJobRequest request, JobsPrincipal principal);

    JobDto getPublicJobById(Long jobId);

    JobDto getCompanyJob(Long companyId, Long jobId, JobsPrincipal principal);

    Page<JobDto> listCompanyJobs(Long companyId, JobPostingStatus status, Pageable pageable, JobsPrincipal principal);

    Page<JobDto> searchPublicJobs(String keyword, String location, String department, Pageable pageable);

    JobCursorPageDto publicJobCards(Instant cursorCreatedAt, Long cursorId, int size);

    JobCursorPageDto companyJobCards(Long companyId, JobPostingStatus status,
                                    Instant cursorCreatedAt, Long cursorId, int size,
                                    JobsPrincipal principal);

    JobDto updateJob(Long companyId, Long jobId, UpdateJobRequest request, JobsPrincipal principal);

    JobDto transitionJobStatus(Long companyId, Long jobId, JobStatusTransitionRequest request, JobsPrincipal principal);

    JobDto publishJob(Long companyId, Long jobId, Long expectedVersion, JobsPrincipal principal);

    JobDto pauseJob(Long companyId, Long jobId, Long expectedVersion, JobsPrincipal principal);

    JobDto closeJob(Long companyId, Long jobId, Long expectedVersion, JobsPrincipal principal);

    JobDto archiveJob(Long companyId, Long jobId, Long expectedVersion, JobsPrincipal principal);

    List<JobAuditEvent> getJobAuditHistory(Long companyId, Long jobId, JobsPrincipal principal);

    JobStatsDto getCompanyJobStats(Long companyId, JobsPrincipal principal);

    // --- Internal Machine Contracts (S2S) ---

    JobEligibilityResponse checkJobEligibility(Long jobId);

    void incrementApplicationCount(Long jobId);

    long getActiveJobCount(Long companyId);

    JobDto getJobInternal(Long jobId);
}
