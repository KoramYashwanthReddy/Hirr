package com.hyrrapp.modules.support.incident.impact.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.incident.impact.dto.*;

import java.util.List;

public interface CrossDepartmentResponseService {

    DepartmentParticipationResponse requestParticipation(Long incidentId, RequestDepartmentParticipationRequest req, UserPrincipal principal);

    List<DepartmentParticipationResponse> getDepartmentParticipations(Long incidentId, UserPrincipal principal);

    DepartmentParticipationResponse updateParticipationStatus(Long incidentId, Long participationId, UpdateDepartmentParticipationRequest req, UserPrincipal principal);

    IncidentResponseRequestResponse createResponseRequest(Long incidentId, CreateResponseRequestDto req, UserPrincipal principal);

    List<IncidentResponseRequestResponse> getResponseRequests(Long incidentId, UserPrincipal principal);

    IncidentResponseRequestResponse getResponseRequestById(Long incidentId, Long requestId, UserPrincipal principal);

    IncidentResponseRequestResponse assignResponseRequest(Long incidentId, Long requestId, AssignResponseRequestDto req, UserPrincipal principal);

    IncidentResponseRequestResponse updateResponseRequestStatus(Long incidentId, Long requestId, UpdateResponseRequestStatusDto req, UserPrincipal principal);

    IncidentResponseRequestResponse recordBlocker(Long incidentId, Long requestId, RecordRequestBlockerDto req, UserPrincipal principal);

    IncidentResponseRequestResponse submitResponse(Long incidentId, Long requestId, SubmitResponseRequestDto req, UserPrincipal principal);

    ResponseDependencyResponse addDependency(Long incidentId, AddResponseDependencyRequest req, UserPrincipal principal);

    void removeDependency(Long incidentId, Long dependencyId, UserPrincipal principal);

    IncidentCoordinationSummaryResponse getCoordinationSummary(Long incidentId, UserPrincipal principal);
}

