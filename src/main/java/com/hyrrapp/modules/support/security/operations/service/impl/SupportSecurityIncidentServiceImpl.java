package com.hyrrapp.modules.support.security.operations.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.audit.platform.dto.RecordAuditEventRequest;
import com.hyrrapp.modules.support.audit.platform.service.SupportAuditPlatformService;
import com.hyrrapp.modules.support.security.operations.dto.*;
import com.hyrrapp.modules.support.security.operations.entity.*;
import com.hyrrapp.modules.support.security.operations.repository.*;
import com.hyrrapp.modules.support.security.operations.service.SupportSecurityIncidentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SupportSecurityIncidentServiceImpl implements SupportSecurityIncidentService {

    private final SupportSecurityIncidentRepository incidentRepository;
    private final SupportIncidentEventRepository eventRepository;
    private final SupportIncidentNoteRepository noteRepository;
    private final SupportIncidentActionRepository actionRepository;
    private final ObjectMapper objectMapper;

    @Autowired(required = false)
    private SupportAuditPlatformService auditPlatformService;

    private static final String CATALOG_RESOURCE_PATH = "architecture/support-incident-response-access-reviews-evidence-catalog.json";

    // Allowed state machine transitions map
    private static final Map<String, Set<String>> ALLOWED_TRANSITIONS = Map.of(
            "NEW", Set.of("TRIAGED", "INVESTIGATING", "FALSE_POSITIVE"),
            "TRIAGED", Set.of("INVESTIGATING", "CONTAINMENT_IN_PROGRESS", "FALSE_POSITIVE"),
            "INVESTIGATING", Set.of("CONTAINMENT_IN_PROGRESS", "REMEDIATION_IN_PROGRESS", "RESOLVED", "FALSE_POSITIVE"),
            "CONTAINMENT_IN_PROGRESS", Set.of("CONTAINED", "INVESTIGATING"),
            "CONTAINED", Set.of("REMEDIATION_IN_PROGRESS", "INVESTIGATING"),
            "REMEDIATION_IN_PROGRESS", Set.of("RECOVERY_IN_PROGRESS", "RESOLVED", "INVESTIGATING"),
            "RECOVERY_IN_PROGRESS", Set.of("RESOLVED", "INVESTIGATING"),
            "RESOLVED", Set.of("CLOSED", "INVESTIGATING"),
            "FALSE_POSITIVE", Set.of("INVESTIGATING"),
            "CLOSED", Set.of("INVESTIGATING")
    );

    @Override
    @Transactional
    public SecurityIncidentDto createIncident(CreateSecurityIncidentRequest request, UserPrincipal principal) {
        assertNotAuditor(principal);

        String reference = "SEC-INC-" + OffsetDateTime.now().getYear() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String reporter = principal != null ? principal.getUsername() : "SECURITY_SYSTEM";

        SupportSecurityIncidentEntity incident = SupportSecurityIncidentEntity.builder()
                .incidentReference(reference)
                .title(request.getTitle())
                .description(request.getDescription())
                .category(request.getCategory())
                .severity(request.getSeverity())
                .priority(request.getPriority())
                .status("NEW")
                .detectionSource(request.getDetectionSource() != null ? request.getDetectionSource() : "MANUAL_REPORT")
                .detectionTimestamp(OffsetDateTime.now())
                .reportedBy(reporter)
                .affectedSystems(request.getAffectedSystems())
                .affectedResources(request.getAffectedResources())
                .companyId(request.getCompanyId())
                .relatedAuditEventId(request.getRelatedAuditEventId())
                .createdAt(OffsetDateTime.now())
                .updatedAt(OffsetDateTime.now())
                .build();

        SupportSecurityIncidentEntity saved = incidentRepository.save(incident);

        // Record creation event
        SupportIncidentEventEntity event = SupportIncidentEventEntity.builder()
                .incidentReference(reference)
                .eventType("INCIDENT_CREATED")
                .previousValue(null)
                .newValue("NEW")
                .actor(reporter)
                .description("Security incident reported: " + request.getTitle())
                .createdAt(OffsetDateTime.now())
                .build();
        eventRepository.save(event);

        recordSecurityAuditEvent("INCIDENT_REPORTED", "SECURITY_INCIDENT", reference, "SUCCESS", reporter);
        log.info("Created security incident {} with severity {}", reference, request.getSeverity());

        return toDto(saved);
    }

    @Override
    @Transactional
    public SecurityIncidentDto transitionStatus(String reference, TransitionIncidentStatusRequest request, UserPrincipal principal) {
        assertNotAuditor(principal);

        SupportSecurityIncidentEntity incident = incidentRepository.findByIncidentReference(reference)
                .orElseThrow(() -> new IllegalArgumentException("Security incident not found: " + reference));

        String currentStatus = incident.getStatus();
        String targetStatus = request.getTargetStatus();
        String actor = principal != null ? principal.getUsername() : "SECURITY_ADMIN";

        Set<String> allowed = ALLOWED_TRANSITIONS.getOrDefault(currentStatus, Collections.emptySet());
        if (!allowed.contains(targetStatus)) {
            log.warn("Invalid incident transition rejected: {} -> {} for incident {}", currentStatus, targetStatus, reference);
            throw new IllegalStateException(String.format("Invalid state transition from %s to %s for incident %s", currentStatus, targetStatus, reference));
        }

        // Validate mandatory rationale for FALSE_POSITIVE
        if ("FALSE_POSITIVE".equalsIgnoreCase(targetStatus)) {
            if (request.getReason() == null || request.getReason().isBlank()) {
                throw new IllegalArgumentException("Documented rationale is mandatory when classifying an incident as FALSE_POSITIVE");
            }
            incident.setFalsePositiveReason(request.getReason());
        }

        // Validate closure details
        if ("CLOSED".equalsIgnoreCase(targetStatus)) {
            if (request.getResolutionSummary() == null || request.getResolutionSummary().isBlank()) {
                throw new IllegalArgumentException("Resolution summary is mandatory when closing a security incident");
            }
            incident.setResolutionSummary(request.getResolutionSummary());
            incident.setClosedAt(OffsetDateTime.now());
            incident.setClosedBy(actor);
        }

        if (request.getRootCauseSummary() != null && !request.getRootCauseSummary().isBlank()) {
            incident.setRootCauseSummary(request.getRootCauseSummary());
        }

        incident.setStatus(targetStatus);
        incident.setUpdatedAt(OffsetDateTime.now());
        SupportSecurityIncidentEntity updated = incidentRepository.save(incident);

        // Record timeline event
        SupportIncidentEventEntity event = SupportIncidentEventEntity.builder()
                .incidentReference(reference)
                .eventType("STATUS_TRANSITION")
                .previousValue(currentStatus)
                .newValue(targetStatus)
                .actor(actor)
                .description(request.getReason() != null ? request.getReason() : ("Status transitioned to " + targetStatus))
                .createdAt(OffsetDateTime.now())
                .build();
        eventRepository.save(event);

        recordSecurityAuditEvent("INCIDENT_STATUS_TRANSITION", "SECURITY_INCIDENT", reference, "SUCCESS", actor);
        log.info("Transitioned incident {} status from {} to {}", reference, currentStatus, targetStatus);

        return toDto(updated);
    }

    @Override
    @Transactional
    public IncidentNoteDto addNote(String reference, AddIncidentNoteRequest request, UserPrincipal principal) {
        assertNotAuditor(principal);

        incidentRepository.findByIncidentReference(reference)
                .orElseThrow(() -> new IllegalArgumentException("Security incident not found: " + reference));

        String author = principal != null ? principal.getUsername() : "INVESTIGATOR";
        SupportIncidentNoteEntity note = SupportIncidentNoteEntity.builder()
                .incidentReference(reference)
                .author(author)
                .noteCategory(request.getNoteCategory() != null ? request.getNoteCategory() : "INVESTIGATION")
                .content(request.getContent())
                .isRestricted(request.getIsRestricted() != null ? request.getIsRestricted() : false)
                .createdAt(OffsetDateTime.now())
                .build();

        SupportIncidentNoteEntity saved = noteRepository.save(note);
        return toNoteDto(saved);
    }

    @Override
    @Transactional
    public IncidentActionDto recordAction(String reference, RecordIncidentActionRequest request, UserPrincipal principal) {
        assertNotAuditor(principal);

        incidentRepository.findByIncidentReference(reference)
                .orElseThrow(() -> new IllegalArgumentException("Security incident not found: " + reference));

        String actionRef = "SEC-ACT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String actor = principal != null ? principal.getUsername() : "SECURITY_ENGINEER";

        SupportIncidentActionEntity action = SupportIncidentActionEntity.builder()
                .actionReference(actionRef)
                .incidentReference(reference)
                .actionType(request.getActionType())
                .targetResource(request.getTargetResource())
                .requestedBy(actor)
                .executionStatus("EXECUTED")
                .executionResult(request.getExecutionResult() != null ? request.getExecutionResult() : "Executed by security operations")
                .executedAt(OffsetDateTime.now())
                .createdAt(OffsetDateTime.now())
                .build();

        SupportIncidentActionEntity saved = actionRepository.save(action);

        SupportIncidentEventEntity event = SupportIncidentEventEntity.builder()
                .incidentReference(reference)
                .eventType("ACTION_EXECUTED")
                .previousValue("PENDING")
                .newValue("EXECUTED")
                .actor(actor)
                .description(String.format("Action [%s] on resource [%s]", request.getActionType(), request.getTargetResource()))
                .createdAt(OffsetDateTime.now())
                .build();
        eventRepository.save(event);

        return toActionDto(saved);
    }

    @Override
    public IncidentDetailDto getIncidentDetail(String reference, UserPrincipal principal) {
        SupportSecurityIncidentEntity incident = incidentRepository.findByIncidentReference(reference)
                .orElseThrow(() -> new IllegalArgumentException("Security incident not found: " + reference));

        List<IncidentEventDto> timeline = eventRepository.findByIncidentReferenceOrderByCreatedAtAsc(reference).stream()
                .map(this::toEventDto)
                .collect(Collectors.toList());

        List<SupportIncidentNoteEntity> notesEntities;
        boolean isAuditor = isAuditorOnly(principal);
        if (isAuditor) {
            notesEntities = noteRepository.findByIncidentReferenceAndIsRestrictedFalseOrderByCreatedAtDesc(reference);
        } else {
            notesEntities = noteRepository.findByIncidentReferenceOrderByCreatedAtDesc(reference);
        }

        List<IncidentNoteDto> notes = notesEntities.stream().map(this::toNoteDto).collect(Collectors.toList());
        List<IncidentActionDto> actions = actionRepository.findByIncidentReferenceOrderByCreatedAtDesc(reference).stream()
                .map(this::toActionDto)
                .collect(Collectors.toList());

        return IncidentDetailDto.builder()
                .incident(toDto(incident))
                .timeline(timeline)
                .notes(notes)
                .actions(actions)
                .build();
    }

    @Override
    public List<SecurityIncidentDto> searchIncidents(SearchIncidentsRequest request, UserPrincipal principal) {
        List<SupportSecurityIncidentEntity> entities;
        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            entities = incidentRepository.findByStatus(request.getStatus());
        } else if (request.getCompanyId() != null) {
            entities = incidentRepository.findByCompanyId(request.getCompanyId());
        } else {
            entities = incidentRepository.findAll();
        }

        return entities.stream().map(this::toDto).collect(Collectors.toList());
    }

    @Override
    public SecurityOperationsCatalogDto getCatalog() {
        try {
            ClassPathResource resource = new ClassPathResource(CATALOG_RESOURCE_PATH);
            try (InputStream is = resource.getInputStream()) {
                return objectMapper.readValue(is, SecurityOperationsCatalogDto.class);
            }
        } catch (Exception e) {
            log.error("Failed to load catalog from {}: {}", CATALOG_RESOURCE_PATH, e.getMessage());
            return SecurityOperationsCatalogDto.builder()
                    .module("MODULE_105")
                    .name("Security Incident Response, Access Reviews & Compliance Evidence Management")
                    .phase("PHASE_21_SECURITY_PRIVACY_COMPLIANCE")
                    .version("1.0.0")
                    .domains(List.of())
                    .securityInvariants(List.of("INV-SEC-OPS-01", "INV-SEC-OPS-02", "INV-SEC-OPS-03"))
                    .build();
        }
    }

    private void recordSecurityAuditEvent(String action, String resourceType, String resourceId, String outcome, String actor) {
        if (auditPlatformService == null) return;
        try {
            RecordAuditEventRequest req = RecordAuditEventRequest.builder()
                    .eventType("SECURITY_INCIDENT_OPERATION")
                    .eventCategory("INCIDENT_RESPONSE")
                    .action(action)
                    .targetResourceType(resourceType)
                    .targetResourceId(resourceId)
                    .outcome(outcome)
                    .metadata(Map.of("actor", actor != null ? actor : "SECURITY_SYSTEM"))
                    .build();
            auditPlatformService.recordEvent(req, null);
        } catch (Exception e) {
            log.warn("Failed to record security audit event: {}", e.getMessage());
        }
    }

    private void assertNotAuditor(UserPrincipal principal) {
        if (isAuditorOnly(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied incident modification", principal.getUsername());
            throw new SecurityException("Auditor zero-mutation guard: Auditors have read-only access to security incidents");
        }
    }

    private boolean isAuditorOnly(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) return false;
        boolean hasAuditor = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPPORT_AUDITOR") || a.getAuthority().equals("ROLE_SUPPORT_QUALITY_AUDITOR"));
        boolean hasAdmin = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN") || a.getAuthority().equals("ROLE_ADMIN"));
        return hasAuditor && !hasAdmin;
    }

    private SecurityIncidentDto toDto(SupportSecurityIncidentEntity e) {
        if (e == null) {
            return null;
        }
        return SecurityIncidentDto.builder()
                .id(e.getId())
                .incidentReference(e.getIncidentReference())
                .title(e.getTitle())
                .description(e.getDescription())
                .category(e.getCategory())
                .severity(e.getSeverity())
                .priority(e.getPriority())
                .status(e.getStatus())
                .detectionSource(e.getDetectionSource())
                .detectionTimestamp(e.getDetectionTimestamp())
                .reportedBy(e.getReportedBy())
                .assignedInvestigator(e.getAssignedInvestigator())
                .incidentOwner(e.getIncidentOwner())
                .affectedSystems(e.getAffectedSystems())
                .affectedResources(e.getAffectedResources())
                .companyId(e.getCompanyId())
                .impactAssessment(e.getImpactAssessment())
                .rootCauseSummary(e.getRootCauseSummary())
                .resolutionSummary(e.getResolutionSummary())
                .falsePositiveReason(e.getFalsePositiveReason())
                .relatedAuditEventId(e.getRelatedAuditEventId())
                .closedAt(e.getClosedAt())
                .closedBy(e.getClosedBy())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private IncidentEventDto toEventDto(SupportIncidentEventEntity e) {
        return IncidentEventDto.builder()
                .id(e.getId())
                .incidentReference(e.getIncidentReference())
                .eventType(e.getEventType())
                .previousValue(e.getPreviousValue())
                .newValue(e.getNewValue())
                .actor(e.getActor())
                .description(e.getDescription())
                .createdAt(e.getCreatedAt())
                .build();
    }

    private IncidentNoteDto toNoteDto(SupportIncidentNoteEntity e) {
        return IncidentNoteDto.builder()
                .id(e.getId())
                .incidentReference(e.getIncidentReference())
                .author(e.getAuthor())
                .noteCategory(e.getNoteCategory())
                .content(e.getContent())
                .isRestricted(e.getIsRestricted())
                .createdAt(e.getCreatedAt())
                .build();
    }

    private IncidentActionDto toActionDto(SupportIncidentActionEntity e) {
        return IncidentActionDto.builder()
                .id(e.getId())
                .actionReference(e.getActionReference())
                .incidentReference(e.getIncidentReference())
                .actionType(e.getActionType())
                .targetResource(e.getTargetResource())
                .requestedBy(e.getRequestedBy())
                .executionStatus(e.getExecutionStatus())
                .executionResult(e.getExecutionResult())
                .executedAt(e.getExecutedAt())
                .createdAt(e.getCreatedAt())
                .build();
    }
}

