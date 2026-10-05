package com.hyrrapp.modules.superadmin.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.superadmin.dto.*;
import org.springframework.data.domain.Pageable;

public interface SuperAdminJobService {

    SuperAdminJobResponse createJob(CreateJobRequest request, String actorEmail);

    PageResponse<SuperAdminJobResponse> getJobs(String query, String status, String company,
                                               String location, String jobType, Pageable pageable);

    SuperAdminJobResponse getJobById(Long id);

    SuperAdminJobResponse updateJobStatus(Long id, String status, String actorEmail);

    void deleteJob(Long id, String actorEmail);

    JobStatsResponse getJobStats();

    java.util.List<com.hyrrapp.modules.application.dto.JobApplicationResponse> getJobApplications(Long jobId);

    java.util.Map<String, Object> getJobCompany(Long jobId);

    java.util.List<java.util.Map<String, Object>> getJobActivityLogs(Long jobId);

    java.util.Map<String, Object> getJobModeration(Long jobId);
}
