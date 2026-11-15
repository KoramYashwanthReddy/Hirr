package com.hyrrapp.modules.support.incident.escalation.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.incident.escalation.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface EscalationManagementService {

    SupportEscalationResponse createEscalation(CreateEscalationRequest req, UserPrincipal principal);

    SupportEscalationResponse getEscalationById(Long id, UserPrincipal principal);

    SupportEscalationResponse getEscalationByReference(String reference, UserPrincipal principal);

    Page<SupportEscalationResponse> searchEscalations(String status, String priority, String category, String ownerId, Boolean isBreached, Boolean incidentLinked, String query, Pageable pageable, UserPrincipal principal);

    SupportEscalationResponse updateEscalation(Long id, UpdateEscalationRequest req, UserPrincipal principal);

    SupportEscalationResponse acceptOrRejectEscalation(Long id, AcceptRejectEscalationRequest req, UserPrincipal principal);

    SupportEscalationResponse assignOwner(Long id, AssignEscalationOwnerRequest req, UserPrincipal principal);

    SupportEscalationResponse acknowledgeEscalation(Long id, AcknowledgeEscalationRequest req, UserPrincipal principal);

    SupportEscalationResponse transferOwner(Long id, TransferEscalationOwnerRequest req, UserPrincipal principal);

    SupportEscalationResponse updatePriority(Long id, UpdateEscalationPriorityRequest req, UserPrincipal principal);

    SupportEscalationResponse pauseOrResumeSla(Long id, PauseSlaRequest req, UserPrincipal principal);

    SupportEscalationResponse resolveEscalation(Long id, ResolveEscalationRequest req, UserPrincipal principal);

    SupportEscalationResponse closeEscalation(Long id, CloseEscalationRequest req, UserPrincipal principal);

    SupportEscalationResponse reopenEscalation(Long id, ReopenEscalationRequest req, UserPrincipal principal);

    EscalationNoteResponse addInternalNote(Long escalationId, CreateInternalNoteRequest req, UserPrincipal principal);

    List<EscalationNoteResponse> getInternalNotes(Long escalationId, UserPrincipal principal);

    List<EscalationOwnershipHistoryResponse> getOwnershipHistory(Long escalationId, UserPrincipal principal);

    List<EscalationTimelineEventResponse> getTimelineEvents(Long escalationId, UserPrincipal principal);

    EscalationDashboardMetricsResponse getDashboardMetrics(UserPrincipal principal);

    EscalationWorkspaceOverviewResponse getWorkspaceOverview(UserPrincipal principal);
}

