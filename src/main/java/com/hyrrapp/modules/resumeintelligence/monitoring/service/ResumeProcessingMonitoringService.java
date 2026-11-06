package com.hyrrapp.modules.resumeintelligence.monitoring.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.monitoring.dto.*;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.FailureCategory;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingJobStatus;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingStageType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ResumeProcessingMonitoringService {

    /**
     * Compute overview KPI metrics for the resume intelligence processing pipeline.
     */
    ResumeProcessingOverviewMetricsDto getOverviewMetrics(Integer timeWindowMinutes);

    /**
     * Retrieve paginated, filtered list of resume processing jobs for administrative inspection.
     */
    Page<ResumeProcessingJobSummaryDto> listProcessingJobs(
            UserPrincipal principal,
            ProcessingJobStatus status,
            ProcessingStageType stage,
            FailureCategory errorCategory,
            String search,
            Pageable pageable
    );

    /**
     * Retrieve detailed operational breakdown of a single processing job including all stage transitions and attempts.
     */
    ResumeProcessingJobDetailDto getJobDetail(UserPrincipal principal, Long jobId);

    /**
     * Generate diagnostic failure distribution and recent failure analysis.
     */
    ResumeProcessingFailureAnalysisDto getFailureAnalysis(UserPrincipal principal);

    /**
     * Execute an authorized, safe administrative retry or manual recovery on a failed or cancelled processing job.
     */
    ResumeProcessingRetryResultDto retryJob(UserPrincipal principal, Long jobId, ResumeProcessingRetryRequest request);

    /**
     * Evaluate current health, worker lease states, and queue backlogs for the processing subsystem.
     */
    ResumeProcessingSubsystemHealthDto getSubsystemHealth();

    /**
     * Retrieve recent administrative operational activities on processing jobs.
     */
    List<ResumeProcessingActivityDto> getRecentActivities(int limit);
}

