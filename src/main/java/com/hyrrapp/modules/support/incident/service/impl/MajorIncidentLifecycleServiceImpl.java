package com.hyrrapp.modules.support.incident.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.incident.dto.*;
import com.hyrrapp.modules.support.incident.entity.MajorIncidentEntity;
import com.hyrrapp.modules.support.incident.entity.MajorIncidentTimelineEventEntity;
import com.hyrrapp.modules.support.incident.repository.MajorIncidentCaseLinkRepository;
import com.hyrrapp.modules.support.incident.repository.MajorIncidentRepository;
import com.hyrrapp.modules.support.incident.repository.MajorIncidentTaskRepository;
import com.hyrrapp.modules.support.incident.repository.MajorIncidentTimelineEventRepository;
import com.hyrrapp.modules.support.incident.sanitizer.MajorIncidentSecretSanitizer;
import com.hyrrapp.modules.support.incident.service.MajorIncidentLifecycleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class MajorIncidentLifecycleServiceImpl implements MajorIncidentLifecycleService {

    private final MajorIncidentRepository incidentRepository;
    private final MajorIncidentCaseLinkRepository caseLinkRepository;
    private final MajorIncidentTaskRepository taskRepository;
    private final MajorIncidentTimelineEventRepository timelineEventRepository;
    private final SupportSecurityEvaluator securityEvaluator;
    private final MajorIncidentSecretSanitizer secretSanitizer;

    private static final Set<String> VALID_SEVERITIES = Set.of("SEV1", "SEV2", "SEV3", "SEV4");

    private static final Map<String, Set<String>> LEGAL_TRANSITIONS = Map.of(
            "DECLARED", Set.of("TRIAGED", "ACTIVE", "CANCELLED"),
            "TRIAGED", Set.of("ACTIVE", "CANCELLED"),
            "ACTIVE", Set.of("MONITORING", "RESOLVED", "CANCELLED"),
            "MONITORING", Set.of("ACTIVE", "RESOLVED", "CLOSED"),
            "RESOLVED", Set.of("MONITORING", "CLOSED", "ACTIVE"),
            "CLOSED", Set.of("ACTIVE"), // Explicit reopening only
            "CANCELLED", Set.of() // Terminal
    );

    @Override
    @Transactional
    public MajorIncidentResponse changeSeverity(Long incidentId, ChangeIncidentSeverityRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canChangeMajorIncidentSeverity(incidentId)) {
            throw new AccessDeniedException("Access denied: cannot change major incident severity");
        }

        MajorIncidentEntity incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Major incident not found with id: " + incidentId));

        checkConcurrency(request.getExpectedVersion(), incident.getVersion());

        String newSev = request.getNewSeverity() != null ? request.getNewSeverity().toUpperCase() : "";
        if (!VALID_SEVERITIES.contains(newSev)) {
            throw new IllegalArgumentException("Invalid severity level: " + request.getNewSeverity() + ". Allowed: SEV1, SEV2, SEV3, SEV4.");
        }

        if (request.getJustification() == null || request.getJustification().trim().length() < 5) {
            throw new IllegalArgumentException("A meaningful severity change justification (min 5 characters) is required.");
        }

        String oldSev = incident.getSeverity();
        if (oldSev.equalsIgnoreCase(newSev)) {
            return mapToResponse(incident);
        }

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        incident.setSeverity(newSev);
        incident.setSeverityJustification(secretSanitizer.sanitize(request.getJustification()));
        incident.setUpdatedAt(LocalDateTime.now());
        MajorIncidentEntity saved = incidentRepository.save(incident);

        recordTimelineEvent(
                saved.getId(),
                saved.getIncidentReference(),
                "SEVERITY_CHANGED",
                String.format("Severity changed from %s to %s. Rationale: %s", oldSev, newSev, request.getJustification()),
                String.format("{\"fromSeverity\":\"%s\",\"toSeverity\":\"%s\",\"justification\":\"%s\"}", oldSev, newSev, request.getJustification()),
                actorId,
                actorName,
                actorRole
        );

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public MajorIncidentResponse transitionStatus(Long incidentId, TransitionIncidentStatusRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canTransitionMajorIncidentStatus(incidentId)) {
            throw new AccessDeniedException("Access denied: cannot transition major incident status");
        }

        MajorIncidentEntity incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Major incident not found with id: " + incidentId));

        checkConcurrency(request.getExpectedVersion(), incident.getVersion());

        String currentStatus = incident.getStatus();
        String targetStatus = request.getTargetStatus() != null ? request.getTargetStatus().toUpperCase() : "";

        if (currentStatus.equalsIgnoreCase(targetStatus)) {
            return mapToResponse(incident);
        }

        Set<String> allowed = LEGAL_TRANSITIONS.getOrDefault(currentStatus, Set.of());
        if (!allowed.contains(targetStatus)) {
            throw new IllegalStateException(String.format(
                    "Illegal lifecycle transition: cannot transition incident %s from %s to %s. Allowed targets: %s",
                    incident.getIncidentReference(), currentStatus, targetStatus, allowed
            ));
        }

        if ("RESOLVED".equals(targetStatus) && (incident.getResolutionSummary() == null || incident.getResolutionSummary().isBlank())) {
            throw new IllegalStateException("Cannot transition to RESOLVED without resolution details. Please invoke the resolution workflow.");
        }

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        incident.setStatus(targetStatus);
        incident.setUpdatedAt(LocalDateTime.now());
        MajorIncidentEntity saved = incidentRepository.save(incident);

        recordTimelineEvent(
                saved.getId(),
                saved.getIncidentReference(),
                "STATUS_TRANSITIONED",
                String.format("Incident status transitioned from %s to %s. Reason: %s", currentStatus, targetStatus, request.getTransitionReason()),
                String.format("{\"fromStatus\":\"%s\",\"toStatus\":\"%s\",\"reason\":\"%s\"}", currentStatus, targetStatus, request.getTransitionReason()),
                actorId,
                actorName,
                actorRole
        );

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public MajorIncidentResponse resolveIncident(Long incidentId, ResolveMajorIncidentRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canResolveMajorIncident(incidentId)) {
            throw new AccessDeniedException("Access denied: cannot resolve major incident");
        }

        MajorIncidentEntity incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Major incident not found with id: " + incidentId));

        checkConcurrency(request.getExpectedVersion(), incident.getVersion());

        if ("CLOSED".equalsIgnoreCase(incident.getStatus()) || "CANCELLED".equalsIgnoreCase(incident.getStatus())) {
            throw new IllegalStateException("Cannot resolve an incident that is already " + incident.getStatus());
        }

        if (request.getResolutionSummary() == null || request.getResolutionSummary().trim().length() < 5) {
            throw new IllegalArgumentException("A meaningful resolution summary (min 5 characters) is required.");
        }

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        String fromStatus = incident.getStatus();
        incident.setStatus("RESOLVED");
        incident.setResolutionSummary(secretSanitizer.sanitize(request.getResolutionSummary()));
        incident.setResolutionType(request.getResolutionType() != null ? request.getResolutionType().toUpperCase() : "PERMANENT_FIX");
        incident.setResolvedById(actorId);
        incident.setResolvedByName(actorName);
        incident.setResolvedAt(LocalDateTime.now());
        incident.setUpdatedAt(LocalDateTime.now());

        MajorIncidentEntity saved = incidentRepository.save(incident);

        recordTimelineEvent(
                saved.getId(),
                saved.getIncidentReference(),
                "INCIDENT_RESOLVED",
                String.format("Major incident marked as RESOLVED by %s (%s). Summary: %s", actorName, incident.getResolutionType(), request.getResolutionSummary()),
                String.format("{\"fromStatus\":\"%s\",\"resolutionType\":\"%s\",\"resolvedBy\":\"%s\"}", fromStatus, incident.getResolutionType(), actorName),
                actorId,
                actorName,
                actorRole
        );

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public MajorIncidentResponse closeIncident(Long incidentId, CloseMajorIncidentRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canCloseMajorIncident(incidentId)) {
            throw new AccessDeniedException("Access denied: cannot close major incident");
        }

        MajorIncidentEntity incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Major incident not found with id: " + incidentId));

        checkConcurrency(request.getExpectedVersion(), incident.getVersion());

        if (!"RESOLVED".equalsIgnoreCase(incident.getStatus()) && !"MONITORING".equalsIgnoreCase(incident.getStatus())) {
            throw new IllegalStateException("Only incidents in RESOLVED or MONITORING status can be formally closed. Current status: " + incident.getStatus());
        }

        if (request.getClosureNotes() == null || request.getClosureNotes().trim().length() < 5) {
            throw new IllegalArgumentException("Formal closure notes (min 5 characters) are required.");
        }

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        String fromStatus = incident.getStatus();
        incident.setStatus("CLOSED");
        incident.setClosureNotes(secretSanitizer.sanitize(request.getClosureNotes()));
        incident.setClosedById(actorId);
        incident.setClosedByName(actorName);
        incident.setClosedAt(LocalDateTime.now());
        incident.setUpdatedAt(LocalDateTime.now());

        MajorIncidentEntity saved = incidentRepository.save(incident);

        recordTimelineEvent(
                saved.getId(),
                saved.getIncidentReference(),
                "INCIDENT_CLOSED",
                String.format("Major incident formally CLOSED by %s. Notes: %s", actorName, request.getClosureNotes()),
                String.format("{\"fromStatus\":\"%s\",\"closedBy\":\"%s\"}", fromStatus, actorName),
                actorId,
                actorName,
                actorRole
        );

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public MajorIncidentResponse cancelIncident(Long incidentId, CancelMajorIncidentRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canCancelMajorIncident(incidentId)) {
            throw new AccessDeniedException("Access denied: cannot cancel major incident");
        }

        MajorIncidentEntity incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Major incident not found with id: " + incidentId));

        checkConcurrency(request.getExpectedVersion(), incident.getVersion());

        if ("CLOSED".equalsIgnoreCase(incident.getStatus())) {
            throw new IllegalStateException("Cannot cancel an incident that is already CLOSED.");
        }

        if (request.getCancellationReason() == null || request.getCancellationReason().trim().length() < 5) {
            throw new IllegalArgumentException("A cancellation reason (min 5 characters) is required.");
        }

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        String fromStatus = incident.getStatus();
        incident.setStatus("CANCELLED");
        incident.setCancellationReason(secretSanitizer.sanitize(request.getCancellationReason()));
        incident.setCancelledById(actorId);
        incident.setCancelledByName(actorName);
        incident.setCancelledAt(LocalDateTime.now());
        incident.setUpdatedAt(LocalDateTime.now());

        MajorIncidentEntity saved = incidentRepository.save(incident);

        recordTimelineEvent(
                saved.getId(),
                saved.getIncidentReference(),
                "INCIDENT_CANCELLED",
                String.format("Major incident CANCELLED by %s. Reason: %s", actorName, request.getCancellationReason()),
                String.format("{\"fromStatus\":\"%s\",\"cancelledBy\":\"%s\"}", fromStatus, actorName),
                actorId,
                actorName,
                actorRole
        );

        return mapToResponse(saved);
    }

    private void checkConcurrency(Long expectedVersion, Long currentVersion) {
        if (expectedVersion != null && !expectedVersion.equals(currentVersion)) {
            throw new IllegalStateException(String.format(
                    "Concurrency conflict: Incident state has been updated by another user (expected version: %d, current version: %d). Please refresh and reapply.",
                    expectedVersion, currentVersion
            ));
        }
    }

    private void recordTimelineEvent(
            Long incidentId, String incidentRef, String eventType, String summary,
            String payload, String actorId, String actorName, String actorRole
    ) {
        MajorIncidentTimelineEventEntity event = MajorIncidentTimelineEventEntity.builder()
                .incidentId(incidentId)
                .incidentReference(incidentRef)
                .eventType(eventType)
                .eventSummary(summary)
                .structuredPayload(payload)
                .actorId(actorId)
                .actorName(actorName)
                .actorRole(actorRole)
                .build();
        timelineEventRepository.save(event);
    }

    private String getActorId(UserPrincipal principal) {
        return principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
    }

    private String getActorName(UserPrincipal principal) {
        return principal != null && principal.getUsername() != null ? principal.getUsername() : "Support Personnel";
    }

    private String getActorRole(UserPrincipal principal) {
        return principal != null && principal.getAuthorities() != null && !principal.getAuthorities().isEmpty()
                ? principal.getAuthorities().iterator().next().getAuthority()
                : "ROLE_SUPPORT_SPECIALIST";
    }

    private MajorIncidentResponse mapToResponse(MajorIncidentEntity entity) {
        long linkedCases = caseLinkRepository.countByIncidentId(entity.getId());
        long openTasks = taskRepository.countByIncidentIdAndStatus(entity.getId(), "PENDING")
                + taskRepository.countByIncidentIdAndStatus(entity.getId(), "IN_PROGRESS");

        return MajorIncidentResponse.builder()
                .id(entity.getId())
                .incidentReference(entity.getIncidentReference())
                .title(entity.getTitle())
                .summary(entity.getSummary())
                .category(entity.getCategory())
                .severity(entity.getSeverity())
                .priority(entity.getPriority())
                .status(entity.getStatus())
                .severityJustification(entity.getSeverityJustification())
                .declaredAt(entity.getDeclaredAt())
                .declaredById(entity.getDeclaredById())
                .declaredByName(entity.getDeclaredByName())
                .declaredByRole(entity.getDeclaredByRole())
                .incidentCommanderId(entity.getIncidentCommanderId())
                .incidentCommanderName(entity.getIncidentCommanderName())
                .incidentCommanderAssignedAt(entity.getIncidentCommanderAssignedAt())
                .originatingCaseId(entity.getOriginatingCaseId())
                .originatingCaseReference(entity.getOriginatingCaseReference())
                .affectedService(entity.getAffectedService())
                .linkedCaseCount(linkedCases)
                .openTaskCount(openTasks)
                .version(entity.getVersion())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

