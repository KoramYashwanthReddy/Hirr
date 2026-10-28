package com.hyrrapp.modules.jobs.authenticity.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.jobs.authenticity.dto.JobFraudReportDto;
import com.hyrrapp.modules.jobs.authenticity.dto.JobFraudReportRequest;
import com.hyrrapp.modules.jobs.authenticity.dto.JobFraudReportStatusUpdateRequest;
import com.hyrrapp.modules.jobs.authenticity.enums.JobFraudReportCategory;
import com.hyrrapp.modules.jobs.authenticity.enums.JobFraudReportStatus;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface JobFraudReportingService {

    JobFraudReportDto submitReport(Long jobId, Long reporterUserId, String reporterEmail, JobFraudReportRequest request);

    PageResponse<JobFraudReportDto> getMyReports(Long reporterUserId, Pageable pageable);

    List<JobFraudReportDto> getMyReports(Long reporterUserId);

    PageResponse<JobFraudReportDto> getReportsQueue(
            JobFraudReportStatus status,
            JobFraudReportCategory category,
            Long jobId,
            String query,
            Pageable pageable
    );

    JobFraudReportDto getReportById(Long reportId);

    JobFraudReportDto updateReportStatus(Long reportId, JobFraudReportStatusUpdateRequest request, String reviewerEmail);
}
