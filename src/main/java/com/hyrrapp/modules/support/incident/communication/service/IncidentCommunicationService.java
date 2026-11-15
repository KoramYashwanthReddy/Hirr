package com.hyrrapp.modules.support.incident.communication.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.incident.communication.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface IncidentCommunicationService {

    IncidentCommunicationResponse createDraft(CreateCommunicationDraftRequest req, UserPrincipal principal);

    IncidentCommunicationResponse getCommunicationById(Long id, UserPrincipal principal);

    IncidentCommunicationResponse getCommunicationByReference(String reference, UserPrincipal principal);

    Page<IncidentCommunicationResponse> searchCommunications(
            Long incidentId, String status, String type, String visibility, String authorId, String query,
            Pageable pageable, UserPrincipal principal);

    IncidentCommunicationResponse updateDraft(Long id, UpdateCommunicationDraftRequest req, UserPrincipal principal);

    IncidentCommunicationResponse submitForApproval(Long id, SubmitForApprovalRequest req, UserPrincipal principal);

    IncidentCommunicationResponse reviewApproval(Long id, ReviewApprovalRequest req, UserPrincipal principal);

    IncidentCommunicationResponse publishCommunication(Long id, PublishCommunicationRequest req, UserPrincipal principal);

    IncidentCommunicationResponse withdrawCommunication(Long id, WithdrawCommunicationRequest req, UserPrincipal principal);

    IncidentCommunicationResponse correctCommunication(Long id, CorrectCommunicationRequest req, UserPrincipal principal);

    List<IncidentCommunicationVersionResponse> getCommunicationVersions(Long communicationId, UserPrincipal principal);

    List<IncidentCommunicationApprovalResponse> getCommunicationApprovals(Long communicationId, UserPrincipal principal);

    List<IncidentCommunicationDeliveryRecordResponse> getDeliveryRecords(Long communicationId, UserPrincipal principal);

    IncidentCommunicationsWorkspaceMetricsResponse getWorkspaceMetrics(UserPrincipal principal);
}

