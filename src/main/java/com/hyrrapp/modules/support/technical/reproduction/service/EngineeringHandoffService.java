package com.hyrrapp.modules.support.technical.reproduction.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.reproduction.dto.*;

import java.util.List;

public interface EngineeringHandoffService {

    EngineeringHandoffDto createEngineeringHandoff(CreateEngineeringHandoffRequest request, UserPrincipal principal);

    EngineeringHandoffDto getEngineeringHandoffById(String handoffId);

    List<EngineeringHandoffDto> getEngineeringHandoffsForCase(String caseId);

    List<EngineeringHandoffDto> getEngineeringHandoffsForReport(String reportId);

    EngineeringHandoffDto updateEngineeringHandoff(String handoffId, UpdateEngineeringHandoffRequest request, UserPrincipal principal);

    HandoffReadinessDto evaluateReadiness(String handoffId);

    EngineeringHandoffDto submitHandoff(String handoffId, UserPrincipal principal);

    EngineeringHandoffDto acceptHandoff(String handoffId, String targetAssigneeId, String targetAssigneeName, UserPrincipal principal);

    EngineeringHandoffDto rejectHandoff(String handoffId, RejectHandoffRequest request, UserPrincipal principal);

    HandoffClarificationDto requestClarification(String handoffId, RequestClarificationRequest request, UserPrincipal principal);

    HandoffClarificationDto respondToClarification(String clarificationId, RespondClarificationRequest request, UserPrincipal principal);

    EngineeringHandoffDto respondFromEngineering(String handoffId, EngineeringResponseRequest request, UserPrincipal principal);

    EngineeringHandoffDto completeHandoff(String handoffId, CompleteHandoffRequest request, UserPrincipal principal);
}
