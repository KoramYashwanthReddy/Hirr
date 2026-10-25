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
}
