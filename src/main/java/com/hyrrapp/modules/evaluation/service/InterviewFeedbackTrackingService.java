package com.hyrrapp.modules.evaluation.service;

import com.hyrrapp.modules.evaluation.dto.ConsolidatedApplicationEvaluationDto;
import com.hyrrapp.modules.evaluation.dto.RecruiterFeedbackDashboardResponse;
import com.hyrrapp.modules.evaluation.dto.RecruiterFeedbackItemDto;

public interface InterviewFeedbackTrackingService {

    /**
     * Retrieve pending and completed interviewer feedback for a company with SLA status.
     */
    RecruiterFeedbackDashboardResponse getFeedbackDashboard(Long companyId, String userEmail);

    /**
     * Send reminder notification to an interviewer for a pending interview evaluation.
     */
    RecruiterFeedbackItemDto sendInterviewerReminder(Long companyId, Long interviewId, String userEmail);

    /**
     * Retrieve consolidated multi-round interview evaluation summary for a candidate application.
     * Enforces confidentiality rules and calculates deterministic consensus metrics.
     */
    ConsolidatedApplicationEvaluationDto getConsolidatedEvaluationForApplication(Long companyId, Long applicationId, String userEmail);
}

