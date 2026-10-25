package com.hyrrapp.applications.service;

import com.hyrrapp.applications.dto.FormValidationResultDto;
import com.hyrrapp.applications.dto.JobSummaryDto;

import java.util.Map;

public interface JobsServiceClient {

    JobSummaryDto getJobSummary(Long jobId);

    FormValidationResultDto validateFormSubmission(Long jobId, Long formVersionId, Map<String, Object> answers);
}
