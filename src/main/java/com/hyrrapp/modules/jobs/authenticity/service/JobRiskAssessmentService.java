package com.hyrrapp.modules.jobs.authenticity.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.jobs.authenticity.dto.JobRiskAssessmentDto;
import com.hyrrapp.modules.jobs.authenticity.dto.JobRiskOverrideRequest;
import com.hyrrapp.modules.jobs.authenticity.enums.JobRiskAssessmentStatus;
import com.hyrrapp.modules.jobs.authenticity.enums.JobRiskLevel;
import org.springframework.data.domain.Pageable;

public interface JobRiskAssessmentService {

    JobRiskAssessmentDto assessJobRisk(Long jobId, String triggerReason);

    JobRiskAssessmentDto getLatestAssessment(Long jobId);

    PageResponse<JobRiskAssessmentDto> getAssessments(
            JobRiskLevel level,
            Boolean requiresReview,
            JobRiskAssessmentStatus status,
            Long jobId,
            Pageable pageable
    );

    JobRiskAssessmentDto overrideAssessment(Long assessmentId, JobRiskOverrideRequest request, String actorEmail);

    boolean isEligibleForPublication(Long jobId);
}
