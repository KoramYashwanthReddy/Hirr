package com.hyrrapp.modules.interview.service;

import com.hyrrapp.modules.interview.dto.InterviewAuditSummaryResponse;
import com.hyrrapp.modules.interview.dto.InterviewCreateRequest;
import com.hyrrapp.modules.interview.dto.InterviewRescheduleRequest;
import com.hyrrapp.modules.interview.dto.InterviewResponse;
import com.hyrrapp.modules.interview.dto.InterviewStatusHistoryResponse;
import com.hyrrapp.modules.interview.dto.InterviewUpdateRequest;

import java.util.List;

public interface InterviewService {

    InterviewResponse createInterview(Long applicationId, InterviewCreateRequest request, String userEmail);

    InterviewResponse getInterviewById(Long id, String userEmail);

    List<InterviewResponse> getInterviewsForApplication(Long applicationId, String userEmail);

    InterviewResponse updateInterview(Long id, InterviewUpdateRequest request, String userEmail);

    InterviewResponse rescheduleInterview(Long id, InterviewRescheduleRequest request, String userEmail);

    InterviewResponse cancelInterview(Long id, String userEmail);

    InterviewResponse completeInterview(Long id, String userEmail);

    InterviewResponse markNoShow(Long id, String userEmail);

    List<InterviewStatusHistoryResponse> getInterviewStatusHistory(Long id, String userEmail);

    List<InterviewResponse> getAllInterviewsForAdmin();

    InterviewAuditSummaryResponse getInterviewAuditSummary();
}
