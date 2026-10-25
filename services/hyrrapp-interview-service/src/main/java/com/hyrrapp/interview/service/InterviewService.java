package com.hyrrapp.interview.service;

import com.hyrrapp.interview.dto.*;
import com.hyrrapp.interview.security.InterviewPrincipal;
import org.springframework.data.domain.Page;

import java.util.List;

public interface InterviewService {

    InterviewResponse createInterview(InterviewCreateRequest request, InterviewPrincipal principal);

    InterviewResponse getInterviewById(Long id, InterviewPrincipal principal);

    Page<InterviewResponse> searchInterviews(InterviewFilterRequest filter, InterviewPrincipal principal);

    InterviewResponse updateInterview(Long id, InterviewUpdateRequest request, InterviewPrincipal principal);

    InterviewResponse rescheduleInterview(Long id, InterviewRescheduleRequest request, InterviewPrincipal principal);

    InterviewResponse confirmInterview(Long id, InterviewPrincipal principal);

    InterviewResponse startInterview(Long id, InterviewPrincipal principal);

    InterviewResponse completeInterview(Long id, InterviewPrincipal principal);

    InterviewResponse cancelInterview(Long id, InterviewCancelRequest request, InterviewPrincipal principal);

    InterviewResponse markNoShow(Long id, InterviewPrincipal principal);

    InterviewParticipantResponse assignParticipant(Long interviewId, InterviewParticipantRequest request, InterviewPrincipal principal);

    void removeParticipant(Long interviewId, Long userId, InterviewPrincipal principal);

    InterviewEvaluationResponse submitEvaluation(Long interviewId, InterviewEvaluationRequest request, InterviewPrincipal principal);

    List<InterviewEvaluationResponse> getEvaluations(Long interviewId, InterviewPrincipal principal);

    InterviewEvaluationResponse getEvaluationById(Long interviewId, Long evaluationId, InterviewPrincipal principal);

    List<InterviewStatusHistoryResponse> getStatusHistory(Long interviewId, InterviewPrincipal principal);

    InterviewSummaryResponse getSummaryMetrics(InterviewPrincipal principal);

    // Internal S2S methods
    InterviewResponse getInterviewInternal(Long id);

    List<InterviewResponse> getInterviewsForApplicationInternal(Long applicationId);
}
