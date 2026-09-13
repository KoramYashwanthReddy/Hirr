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
}
