package com.hyrrapp.modules.support.selfservice.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.selfservice.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface TroubleshootingService {

    // 1. User Troubleshooting Journey & Discovery
    List<TroubleshootingFlowDto> getEligibleFlows(String context, String issueType, UserPrincipal user);

    TroubleshootingFlowDto getFlowDetail(String flowId, UserPrincipal user);

    TroubleshootingSessionDto startSession(StartTroubleshootingSessionRequest request, UserPrincipal user, String clientIp);

    TroubleshootingSessionDto getSession(String sessionId, UserPrincipal user);

    TroubleshootingSessionDto submitAnswer(String sessionId, SubmitSessionAnswerRequest request, UserPrincipal user);

    TroubleshootingSessionDto resumeSession(String sessionId, UserPrincipal user);

    TroubleshootingSessionDto completeSession(String sessionId, UserPrincipal user);

    TroubleshootingSessionDto recordResolution(String sessionId, RecordResolutionRequest request, UserPrincipal user);

    TroubleshootingSessionDto escalateToSupport(String sessionId, EscalateSessionRequest request, UserPrincipal user, String clientIp);

    // 2. Flow Administration & Lifecycle Governance
    Page<TroubleshootingFlowDto> listAdminFlows(String query, String lifecycleState, String context, Pageable pageable);

    TroubleshootingFlowDto getAdminFlow(String flowId);

    TroubleshootingFlowDto createFlow(CreateTroubleshootingFlowRequest request, String actorName);

    TroubleshootingFlowDto updateFlow(String flowId, UpdateTroubleshootingFlowRequest request, String actorName);

    TroubleshootingValidationResultDto validateFlow(String flowId);

    TroubleshootingValidationResultDto validateFlowDefinition(TroubleshootingFlowDto flow);

    TroubleshootingFlowDto publishFlow(String flowId, String actorName);

    TroubleshootingFlowDto archiveFlow(String flowId, String actorName);

    // 3. Operational Deflection Metrics
    SupportDeflectionMetricsDto getDeflectionMetrics();
}

