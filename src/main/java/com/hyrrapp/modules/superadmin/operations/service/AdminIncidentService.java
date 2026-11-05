package com.hyrrapp.modules.superadmin.operations.service;

import com.hyrrapp.modules.superadmin.operations.dto.*;
import com.hyrrapp.modules.superadmin.operations.enums.IncidentLifecycleStatus;
import com.hyrrapp.modules.superadmin.operations.enums.IncidentSeverity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface AdminIncidentService {

    AdminIncidentDto createIncident(CreateIncidentRequest request, String reporterEmail, String correlationId, String traceId);

    AdminIncidentDto createIncidentFromAlert(String alertId, String title, String severity, String affectedService, String correlationId, String traceId, String reporterEmail);

    AdminIncidentDto updateIncidentStatus(String incidentId, UpdateIncidentStatusRequest request, String actorEmail);

    AdminIncidentDto assignIncident(String incidentId, String assignedTo, String actorEmail);

    AdminIncidentTimelineDto addTimelineNote(String incidentId, AddIncidentTimelineRequest request, String actorEmail);

    AdminIncidentDto getIncidentById(String incidentId);

    Page<AdminIncidentDto> listIncidents(IncidentLifecycleStatus status, IncidentSeverity severity, String service, Pageable pageable);

    long countOpenIncidents();

    long countCriticalIncidents();
}

