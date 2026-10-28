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

    SuperAdminPlatformJobDashboardDto getPlatformDashboard();

    SuperAdminJobResponse performLifecycleAction(Long id, SuperAdminJobActionRequest request, String actorEmail);

    CompanyJobActivitySummaryDto getCompanyJobActivity(Long companyId);

    PageResponse<CompanyJobActivitySummaryDto> getAllCompanyJobActivities(Pageable pageable);

    PlatformQuotaOversightDto getQuotaOversight();

    PageResponse<SuperAdminJobModerationCaseDto> getJobModerationCases(String status, String query, Pageable pageable);

    SuperAdminJobModerationCaseDto recordModerationDecision(Long reportId, SuperAdminModerationDecisionRequest request, String actorEmail);

    java.util.Map<String, Object> getJobDetail(Long jobId);

    java.util.List<com.hyrrapp.modules.application.dto.JobApplicationResponse> getJobApplications(Long jobId);

    java.util.Map<String, Object> getJobCompany(Long jobId);

    java.util.List<java.util.Map<String, Object>> getJobActivityLogs(Long jobId);

    java.util.Map<String, Object> getJobModeration(Long jobId);
}
