package com.hyrrapp.modules.support.incident.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.incident.dto.*;

import java.util.List;

public interface MajorIncidentCoordinationService {

    MajorIncidentAssignmentHistoryResponse assignIncidentCommander(Long incidentId, AssignIncidentCommanderRequest request, UserPrincipal principal);

    List<MajorIncidentAssignmentHistoryResponse> getAssignmentHistory(Long incidentId, UserPrincipal principal);

    MajorIncidentCaseLinkResponse linkSupportCase(Long incidentId, LinkSupportCaseRequest request, UserPrincipal principal);

    void unlinkSupportCase(Long incidentId, String caseId, UnlinkSupportCaseRequest request, UserPrincipal principal);

    List<MajorIncidentCaseLinkResponse> getLinkedCases(Long incidentId, UserPrincipal principal);

    List<MajorIncidentTimelineEventResponse> getTimelineEvents(Long incidentId, UserPrincipal principal);

    MajorIncidentNoteResponse addInternalNote(Long incidentId, AddIncidentNoteRequest request, UserPrincipal principal);

    List<MajorIncidentNoteResponse> getInternalNotes(Long incidentId, UserPrincipal principal);

    MajorIncidentTaskResponse createTask(Long incidentId, CreateIncidentTaskRequest request, UserPrincipal principal);

    MajorIncidentTaskResponse updateTask(Long incidentId, Long taskId, UpdateIncidentTaskRequest request, UserPrincipal principal);

    MajorIncidentTaskResponse completeTask(Long incidentId, Long taskId, CompleteIncidentTaskRequest request, UserPrincipal principal);

    List<MajorIncidentTaskResponse> getTasks(Long incidentId, UserPrincipal principal);

    MajorIncidentRelationshipResponse linkRelatedIncident(Long sourceIncidentId, LinkRelatedIncidentRequest request, UserPrincipal principal);

    List<MajorIncidentRelationshipResponse> getRelationships(Long incidentId, UserPrincipal principal);
}

