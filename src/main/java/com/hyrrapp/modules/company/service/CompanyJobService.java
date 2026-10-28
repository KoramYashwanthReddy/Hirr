package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.company.dto.CompanyJobDto;
import com.hyrrapp.modules.company.dto.CompanyJobStatsDto;
import org.springframework.data.domain.Pageable;

public interface CompanyJobService {

    PageResponse<CompanyJobDto> getCompanyJobs(Long companyId, String search, String status, String department, String location, String sort, Pageable pageable);

    CompanyJobStatsDto getCompanyJobStats(Long companyId);

    CompanyJobDto getJobDetails(Long companyId, Long jobId);

    CompanyJobDto createJob(Long companyId, CompanyJobDto dto, String currentUsername);

    CompanyJobDto updateJob(Long companyId, Long jobId, CompanyJobDto dto);

    CompanyJobDto updateJobStatus(Long companyId, Long jobId, String status);

    CompanyJobDto publishJob(Long companyId, Long jobId, String username);

    CompanyJobDto pauseJob(Long companyId, Long jobId, String username);

    CompanyJobDto closeJob(Long companyId, Long jobId, String username);

    CompanyJobDto archiveJob(Long companyId, Long jobId, String username);

    void deleteJob(Long companyId, Long jobId);

    java.util.Map<String, Object> generateJobShareLink(Long companyId, Long jobId, String channel);

    CompanyJobDto duplicateJob(Long companyId, Long jobId, String currentUsername);

    CompanyJobDto assignRecruiter(Long companyId, Long jobId, Long recruiterUserId, String currentUsername);

    CompanyJobDto assignHiringManager(Long companyId, Long jobId, Long hiringManagerUserId, String currentUsername);

    com.hyrrapp.modules.company.dto.CompanyJobDashboardDto getDashboardSummary(Long companyId);

    java.util.List<com.hyrrapp.modules.company.dto.JobActivityDto> getJobActivity(Long companyId, Long jobId);

    CompanyJobDto submitForApproval(Long companyId, Long jobId, String notes, String username, Long version);

    CompanyJobDto approveJob(Long companyId, Long jobId, String notes, String username, Long version);

    CompanyJobDto rejectJob(Long companyId, Long jobId, String reason, String username, Long version);

    CompanyJobDto resumeJob(Long companyId, Long jobId, String username, Long version);

    CompanyJobDto reopenJob(Long companyId, Long jobId, String username, Long version);
}
