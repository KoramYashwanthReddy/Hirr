package com.hyrrapp.modules.support.incident.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.incident.dto.*;

public interface MajorIncidentLifecycleService {

    MajorIncidentResponse changeSeverity(Long incidentId, ChangeIncidentSeverityRequest request, UserPrincipal principal);

    MajorIncidentResponse transitionStatus(Long incidentId, TransitionIncidentStatusRequest request, UserPrincipal principal);

    MajorIncidentResponse resolveIncident(Long incidentId, ResolveMajorIncidentRequest request, UserPrincipal principal);

    MajorIncidentResponse closeIncident(Long incidentId, CloseMajorIncidentRequest request, UserPrincipal principal);

    MajorIncidentResponse cancelIncident(Long incidentId, CancelMajorIncidentRequest request, UserPrincipal principal);
}

