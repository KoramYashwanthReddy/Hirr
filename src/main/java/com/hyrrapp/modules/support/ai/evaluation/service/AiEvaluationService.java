package com.hyrrapp.modules.support.ai.evaluation.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.ai.evaluation.dto.AiEvaluationResponse;
import com.hyrrapp.modules.support.ai.evaluation.dto.EvaluateAiOutputRequest;

import java.util.List;

public interface AiEvaluationService {
    AiEvaluationResponse evaluateAiOutput(EvaluateAiOutputRequest request, UserPrincipal principal);
    AiEvaluationResponse getEvaluation(String evaluationId);
    List<AiEvaluationResponse> getEvaluationsForTicket(String ticketReference);
    List<AiEvaluationResponse> getRecentEvaluations(int limit);
}

