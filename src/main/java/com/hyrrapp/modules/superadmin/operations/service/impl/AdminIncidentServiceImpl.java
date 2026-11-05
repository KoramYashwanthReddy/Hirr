package com.hyrrapp.modules.superadmin.operations.service.impl;

import com.hyrrapp.common.observability.logging.SensitiveDataRedactor;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.operations.dto.*;
import com.hyrrapp.modules.superadmin.operations.entity.AdminIncidentEntity;
import com.hyrrapp.modules.superadmin.operations.entity.AdminIncidentTimelineEntity;
import com.hyrrapp.modules.superadmin.operations.enums.IncidentCategory;
import com.hyrrapp.modules.superadmin.operations.enums.IncidentLifecycleStatus;
import com.hyrrapp.modules.superadmin.operations.enums.IncidentSeverity;
import com.hyrrapp.modules.superadmin.operations.repository.AdminIncidentRepository;
import com.hyrrapp.modules.superadmin.operations.repository.AdminIncidentTimelineRepository;
import com.hyrrapp.modules.superadmin.operations.service.AdminIncidentService;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminIncidentServiceImpl implements AdminIncidentService {

    private final AdminIncidentRepository incidentRepository;
    private final AdminIncidentTimelineRepository timelineRepository;
    private final SuperAdminAuditLogService auditLogService;

    @Override
    @Transactional
    public AdminIncidentDto createIncident(CreateIncidentRequest request, String reporterEmail, String correlationId, String traceId) {
        String incidentId = generateIncidentId();
        String safeTitle = SensitiveDataRedactor.redact(request.getTitle());
        String safeDesc = SensitiveDataRedactor.redact(request.getDescription());

        AdminIncidentEntity entity = AdminIncidentEntity.builder()
                .incidentId(incidentId)
                .title(safeTitle)
                .description(safeDesc)
                .category(request.getCategory())
                .severity(request.getSeverity())
                .status(IncidentLifecycleStatus.OPEN)
                .affectedService(request.getAffectedService())
                .tenantId(request.getTenantId())
                .assignedTo(request.getAssignedTo())
                .reportedBy(reporterEmail != null ? reporterEmail : "SYSTEM")
                .linkedAlertId(request.getLinkedAlertId())
                .correlationId(correlationId)
                .traceId(traceId)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        AdminIncidentEntity saved = incidentRepository.save(entity);

        // Record initial timeline entry
        timelineRepository.save(AdminIncidentTimelineEntity.builder()
                .incidentId(incidentId)
                .actor(saved.getReportedBy())
                .action("INCIDENT_DECLARED")
                .note("Incident declared with severity " + request.getSeverity() + " in category " + request.getCategory())
                .createdAt(LocalDateTime.now())
                .build());

        // Audit Trail
        auditLogService.logAction(
                null,
                saved.getReportedBy(),
                null,
                null,
                "INCIDENT_DECLARED",
                "Incident declared: " + incidentId + " - " + safeTitle,
                "SECURITY_INCIDENT",
                mapSeverityToAudit(request.getSeverity()),
                "SUCCESS",
                request.getTenantId(),
                "{\"incidentId\":\"" + incidentId + "\",\"severity\":\"" + request.getSeverity() + "\"}"
        );

        log.warn("[INCIDENT-CREATED] {} (Severity: {}, Service: {}) reported by {}",
                incidentId, request.getSeverity(), request.getAffectedService(), saved.getReportedBy());

        return toDto(saved);
    }

    @Override
    @Transactional
    public AdminIncidentDto createIncidentFromAlert(String alertId, String title, String severityStr,
                                                   String affectedService, String correlationId,
                                                   String traceId, String reporterEmail) {
        IncidentSeverity severity = IncidentSeverity.SEV_2_HIGH;
        if (severityStr != null && severityStr.toUpperCase().contains("CRITICAL")) {
            severity = IncidentSeverity.SEV_1_CRITICAL;
        } else if (severityStr != null && severityStr.toUpperCase().contains("MODERATE")) {
            severity = IncidentSeverity.SEV_3_MODERATE;
        } else if (severityStr != null && severityStr.toUpperCase().contains("LOW")) {
            severity = IncidentSeverity.SEV_4_LOW;
        }

        CreateIncidentRequest req = CreateIncidentRequest.builder()
                .title("Alert Triggered: " + title)
                .description("Automated incident created from Module 34 Alert [" + alertId + "]. Affected service: " + affectedService)
                .category(IncidentCategory.AVAILABILITY)
                .severity(severity)
                .affectedService(affectedService != null ? affectedService : "hyrrapp-monolith")
                .linkedAlertId(alertId)
                .correlationId(correlationId)
                .traceId(traceId)
                .build();

        return createIncident(req, reporterEmail != null ? reporterEmail : "ALERT_MONITOR", correlationId, traceId);
    }

    @Override
    @Transactional
    public AdminIncidentDto updateIncidentStatus(String incidentId, UpdateIncidentStatusRequest request, String actorEmail) {
        AdminIncidentEntity incident = incidentRepository.findByIncidentId(incidentId)
                .orElseThrow(() -> new IllegalArgumentException("Incident not found: " + incidentId));

        validateTransition(incident.getStatus(), request.getTargetStatus());

        IncidentLifecycleStatus oldStatus = incident.getStatus();
        incident.setStatus(request.getTargetStatus());
        incident.setUpdatedAt(LocalDateTime.now());

        if (request.getTargetStatus() == IncidentLifecycleStatus.ACKNOWLEDGED && incident.getAcknowledgedAt() == null) {
            incident.setAcknowledgedAt(LocalDateTime.now());
        } else if (request.getTargetStatus() == IncidentLifecycleStatus.RESOLVED && incident.getResolvedAt() == null) {
            incident.setResolvedAt(LocalDateTime.now());
        } else if (request.getTargetStatus() == IncidentLifecycleStatus.CLOSED && incident.getClosedAt() == null) {
            incident.setClosedAt(LocalDateTime.now());
        }

        if (request.getRootCause() != null && !request.getRootCause().isBlank()) {
            incident.setRootCause(SensitiveDataRedactor.redact(request.getRootCause()));
        }
        if (request.getResolutionSummary() != null && !request.getResolutionSummary().isBlank()) {
            incident.setResolutionSummary(SensitiveDataRedactor.redact(request.getResolutionSummary()));
        }

        AdminIncidentEntity updated = incidentRepository.save(incident);

        String safeNote = request.getNote() != null ? SensitiveDataRedactor.redact(request.getNote()) : "Status updated from " + oldStatus + " to " + request.getTargetStatus();

        timelineRepository.save(AdminIncidentTimelineEntity.builder()
                .incidentId(incidentId)
                .actor(actorEmail)
                .action("STATUS_CHANGED")
                .note(safeNote)
                .createdAt(LocalDateTime.now())
                .build());

        auditLogService.logAction(
                null,
                actorEmail,
                null,
                null,
                "INCIDENT_STATUS_UPDATED",
                "Incident " + incidentId + " transitioned from " + oldStatus + " to " + request.getTargetStatus(),
                "SECURITY_INCIDENT",
                mapSeverityToAudit(incident.getSeverity()),
                "SUCCESS",
                incident.getTenantId(),
                "{\"incidentId\":\"" + incidentId + "\",\"from\":\"" + oldStatus + "\",\"to\":\"" + request.getTargetStatus() + "\"}"
        );

        log.info("[INCIDENT-STATUS] {} {} -> {} by {}", incidentId, oldStatus, request.getTargetStatus(), actorEmail);
        return toDto(updated);
    }

    @Override
    @Transactional
    public AdminIncidentDto assignIncident(String incidentId, String assignedTo, String actorEmail) {
        AdminIncidentEntity incident = incidentRepository.findByIncidentId(incidentId)
                .orElseThrow(() -> new IllegalArgumentException("Incident not found: " + incidentId));

        incident.setAssignedTo(assignedTo);
        incident.setUpdatedAt(LocalDateTime.now());
        AdminIncidentEntity updated = incidentRepository.save(incident);

        timelineRepository.save(AdminIncidentTimelineEntity.builder()
                .incidentId(incidentId)
                .actor(actorEmail)
                .action("INCIDENT_ASSIGNED")
                .note("Assigned to " + assignedTo)
                .createdAt(LocalDateTime.now())
                .build());

        auditLogService.logAction(
                null,
                actorEmail,
                null,
                null,
                "INCIDENT_ASSIGNED",
                "Incident " + incidentId + " assigned to " + assignedTo,
                "SECURITY_INCIDENT",
                AuditSeverity.MEDIUM,
                "SUCCESS",
                incident.getTenantId(),
                "{\"incidentId\":\"" + incidentId + "\",\"assignedTo\":\"" + assignedTo + "\"}"
        );

        return toDto(updated);
    }

    @Override
    @Transactional
    public AdminIncidentTimelineDto addTimelineNote(String incidentId, AddIncidentTimelineRequest request, String actorEmail) {
        AdminIncidentEntity incident = incidentRepository.findByIncidentId(incidentId)
                .orElseThrow(() -> new IllegalArgumentException("Incident not found: " + incidentId));

        String safeNote = SensitiveDataRedactor.redact(request.getNote());
        AdminIncidentTimelineEntity timeline = timelineRepository.save(AdminIncidentTimelineEntity.builder()
                .incidentId(incidentId)
                .actor(actorEmail)
                .action(request.getAction())
                .note(safeNote)
                .createdAt(LocalDateTime.now())
                .build());

        incident.setUpdatedAt(LocalDateTime.now());
        incidentRepository.save(incident);

        auditLogService.logAction(
                null,
                actorEmail,
                null,
                null,
                "INCIDENT_NOTE_ADDED",
                "Investigation note appended to incident " + incidentId,
                "SECURITY_INCIDENT",
                AuditSeverity.LOW,
                "SUCCESS",
                incident.getTenantId(),
                "{\"incidentId\":\"" + incidentId + "\"}"
        );

        return AdminIncidentTimelineDto.builder()
                .id(timeline.getId())
                .incidentId(timeline.getIncidentId())
                .actor(timeline.getActor())
                .action(timeline.getAction())
                .note(timeline.getNote())
                .createdAt(timeline.getCreatedAt())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public AdminIncidentDto getIncidentById(String incidentId) {
        AdminIncidentEntity incident = incidentRepository.findByIncidentId(incidentId)
                .orElseThrow(() -> new IllegalArgumentException("Incident not found: " + incidentId));
        return toDtoWithTimeline(incident);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AdminIncidentDto> listIncidents(IncidentLifecycleStatus status, IncidentSeverity severity, String service, Pageable pageable) {
        return incidentRepository.searchIncidents(status, severity, service, pageable).map(this::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public long countOpenIncidents() {
        return incidentRepository.countByStatus(IncidentLifecycleStatus.OPEN) +
               incidentRepository.countByStatus(IncidentLifecycleStatus.ACKNOWLEDGED) +
               incidentRepository.countByStatus(IncidentLifecycleStatus.INVESTIGATING);
    }

    @Override
    @Transactional(readOnly = true)
    public long countCriticalIncidents() {
        return incidentRepository.countBySeverityAndStatusNotIn(
                IncidentSeverity.SEV_1_CRITICAL,
                List.of(IncidentLifecycleStatus.RESOLVED, IncidentLifecycleStatus.CLOSED)
        );
    }

    private void validateTransition(IncidentLifecycleStatus current, IncidentLifecycleStatus target) {
        if (current == target) return;

        boolean valid = switch (current) {
            case OPEN -> target == IncidentLifecycleStatus.ACKNOWLEDGED ||
                         target == IncidentLifecycleStatus.INVESTIGATING ||
                         target == IncidentLifecycleStatus.CLOSED;
            case ACKNOWLEDGED -> target == IncidentLifecycleStatus.INVESTIGATING ||
                                 target == IncidentLifecycleStatus.MITIGATED ||
                                 target == IncidentLifecycleStatus.RESOLVED;
            case INVESTIGATING -> target == IncidentLifecycleStatus.MITIGATED ||
                                  target == IncidentLifecycleStatus.RESOLVED;
            case MITIGATED -> target == IncidentLifecycleStatus.RESOLVED ||
                              target == IncidentLifecycleStatus.INVESTIGATING;
            case RESOLVED -> target == IncidentLifecycleStatus.CLOSED ||
                             target == IncidentLifecycleStatus.INVESTIGATING;
            case CLOSED -> target == IncidentLifecycleStatus.OPEN; // Reopened
        };

        if (!valid) {
            throw new IllegalStateException("Invalid incident transition from " + current + " to " + target);
        }
    }

    private String generateIncidentId() {
        return "INC-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) +
               "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }

    private AuditSeverity mapSeverityToAudit(IncidentSeverity severity) {
        return switch (severity) {
            case SEV_1_CRITICAL -> AuditSeverity.CRITICAL;
            case SEV_2_HIGH -> AuditSeverity.HIGH;
            case SEV_3_MODERATE -> AuditSeverity.MEDIUM;
            case SEV_4_LOW -> AuditSeverity.LOW;
        };
    }

    private AdminIncidentDto toDto(AdminIncidentEntity e) {
        return AdminIncidentDto.builder()
                .id(e.getId())
                .incidentId(e.getIncidentId())
                .title(e.getTitle())
                .description(e.getDescription())
                .category(e.getCategory())
                .severity(e.getSeverity())
                .status(e.getStatus())
                .affectedService(e.getAffectedService())
                .tenantId(e.getTenantId())
                .assignedTo(e.getAssignedTo())
                .reportedBy(e.getReportedBy())
                .linkedAlertId(e.getLinkedAlertId())
                .correlationId(e.getCorrelationId())
                .traceId(e.getTraceId())
                .resolutionSummary(e.getResolutionSummary())
                .rootCause(e.getRootCause())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .acknowledgedAt(e.getAcknowledgedAt())
                .resolvedAt(e.getResolvedAt())
                .closedAt(e.getClosedAt())
                .build();
    }

    private AdminIncidentDto toDtoWithTimeline(AdminIncidentEntity e) {
        AdminIncidentDto dto = toDto(e);
        List<AdminIncidentTimelineDto> tl = timelineRepository.findByIncidentIdOrderByCreatedAtAsc(e.getIncidentId()).stream()
                .map(t -> AdminIncidentTimelineDto.builder()
                        .id(t.getId())
                        .incidentId(t.getIncidentId())
                        .actor(t.getActor())
                        .action(t.getAction())
                        .note(t.getNote())
                        .createdAt(t.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
        dto.setTimeline(tl);
        return dto;
    }
}

