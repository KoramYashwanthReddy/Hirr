package com.hyrrapp.modules.evaluation.service;

import com.hyrrapp.modules.evaluation.dto.*;

import java.util.List;

public interface InterviewEvaluationEngine {

    ScorecardResponse getScorecardForInterview(Long interviewId, Long currentUserId);

    StructuredEvaluationResponse getMyEvaluation(Long interviewId, Long currentUserId);

    StructuredEvaluationResponse saveDraft(Long interviewId, EvaluationDraftRequest request, Long currentUserId);

    StructuredEvaluationResponse submitEvaluation(Long interviewId, EvaluationSubmitRequest request, Long currentUserId);

    StructuredEvaluationResponse reopenEvaluation(Long interviewId, Long interviewerId, EvaluationReopenRequest request, Long currentUserId);

    EvaluationCompletenessResponse getEvaluationCompleteness(Long interviewId, Long currentUserId);

    EvaluationSummaryContract getEvaluationSummaryForHiringDecision(Long interviewId, Long currentUserId);

    List<StructuredEvaluationResponse> getEvaluationsForInterview(Long interviewId, Long currentUserId);
}

