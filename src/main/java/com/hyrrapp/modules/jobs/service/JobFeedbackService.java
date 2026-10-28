package com.hyrrapp.modules.jobs.service;

import com.hyrrapp.modules.jobs.dto.JobFeedbackDto;
import com.hyrrapp.modules.jobs.dto.JobFeedbackRequest;

import java.util.List;

public interface JobFeedbackService {

    JobFeedbackDto submitFeedback(Long userId, String userEmail, Long jobId, JobFeedbackRequest request);

    List<JobFeedbackDto> getMyFeedbackForJob(Long userId, Long jobId);
}
