package com.hyrrapp.modules.support.security.operations.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.security.operations.dto.*;

import java.util.List;

public interface SupportSecurityIncidentService {

    SecurityIncidentDto createIncident(CreateSecurityIncidentRequest request, UserPrincipal principal);

    SecurityIncidentDto transitionStatus(String reference, TransitionIncidentStatusRequest request, UserPrincipal principal);

    IncidentNoteDto addNote(String reference, AddIncidentNoteRequest request, UserPrincipal principal);

    IncidentActionDto recordAction(String reference, RecordIncidentActionRequest request, UserPrincipal principal);

    IncidentDetailDto getIncidentDetail(String reference, UserPrincipal principal);

    List<SecurityIncidentDto> searchIncidents(SearchIncidentsRequest request, UserPrincipal principal);

    SecurityOperationsCatalogDto getCatalog();
}

