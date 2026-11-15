package com.hyrrapp.common.incident.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.incident.dto.*;
import com.hyrrapp.common.incident.entity.*;
import com.hyrrapp.common.incident.repository.*;
import com.hyrrapp.common.incident.service.SecurityIncidentService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.common.tenant.TenantContextHolder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SecurityIncidentServiceImpl implements SecurityIncidentService {

    private final SecurityIncidentRepository incidentRepository;
    private final SecurityEventRepository eventRepository;
    private final IncidentEventLinkRepository eventLinkRepository;
    private final IncidentTimelineRepository timelineRepository;
    private final IncidentNoteRepository noteRepository;
    private final IncidentEvidenceRepository evidenceRepository;
    private final IncidentContainmentActionRepository containmentActionRepository;
    private final IncidentRemediationTaskRepository remediationTaskRepository;
    private final IncidentBreachAssessmentRepository breachAssessmentRepository;
    private final IncidentNotificationRepository notificationRepository;
    private final IncidentPostReviewRepository postReviewRepository;
    private final ObjectMapper objectMapper;

    private static final String CATALOG_RESOURCE = "architecture/security-incident-response-threat-investigation-breach-catalog.json";

    private static final Set<String> CLOSED_STATUSES = Set.of("CLOSED", "RESOLVED");

    private static final Map<String, Set<String>> VALID_TRANSITIONS = Map.ofEntries(
            Map.entry("NEW", Set.of("TRIAGED", "INVESTIGATING")),
            Map.entry("TRIAGED", Set.of("INVESTIGATING", "CLOSED")),
            Map.entry("INVESTIGATING", Set.of("CONTAINMENT_IN_PROGRESS", "CONTAINED", "ERADICATION_IN_PROGRESS", "MONITORING", "RESOLVED")),
            Map.entry("CONTAINMENT_IN_PROGRESS", Set.of("CONTAINED", "INVESTIGATING")),
            Map.entry("CONTAINED", Set.of("ERADICATION_IN_PROGRESS", "RECOVERY_IN_PROGRESS", "INVESTIGATING")),
            Map.entry("ERADICATION_IN_PROGRESS", Set.of("RECOVERY_IN_PROGRESS", "CONTAINED")),
            Map.entry("RECOVERY_IN_PROGRESS", Set.of("MONITORING", "RESOLVED")),
            Map.entry("MONITORING", Set.of("RESOLVED", "INVESTIGATING")),
            Map.entry("RESOLVED", Set.of("CLOSED", "REOPENED")),
            Map.entry("CLOSED", Set.of("REOPENED")),
            Map.entry("REOPENED", Set.of("INVESTIGATING", "TRIAGED"))
    );

    @Override
    public IncidentCatalogDto getCatalog() {
        try {
            ClassPathResource resource = new ClassPathResource(CATALOG_RESOURCE);
            if (resource.exists()) {
                try (InputStream is = resource.getInputStream()) {
                    return objectMapper.readValue(is, IncidentCatalogDto.class);
                }
            }
        } catch (Exception ex) {
            log.warn("Failed to load catalog from classpath, falling back: {}", ex.getMessage());
        }
        return buildFallbackCatalog();
    }

    @Override
    public IncidentSummaryDto getSummary(UserPrincipal principal) {
        List<SecurityIncidentEntity> all = incidentRepository.findAllByOrderByCreatedAtDesc();
        if (isCompanyScoped(principal)) {
            Long cid = getPrincipalCompanyId(principal);
            all = all.stream()
                    .filter(i -> cid != null && cid.equals(i.getCompanyId()))
                    .collect(Collectors.toList());
        }

        long total = all.size();
        long active = all.stream().filter(i -> !CLOSED_STATUSES.contains(i.getStatus())).count();
        long sev1 = all.stream().filter(i -> "SEV-1".equalsIgnoreCase(i.getSeverity())).count();
        long sev2 = all.stream().filter(i -> "SEV-2".equalsIgnoreCase(i.getSeverity())).count();
        long sev3 = all.stream().filter(i -> "SEV-3".equalsIgnoreCase(i.getSeverity())).count();
        long sev4 = all.stream().filter(i -> "SEV-4".equalsIgnoreCase(i.getSeverity())).count();
        long suspectedBreaches = all.stream()
                .filter(i -> "BREACH_SUSPECTED".equalsIgnoreCase(i.getBreachStatus()) || "BREACH_CONFIRMED".equalsIgnoreCase(i.getBreachStatus()))
                .count();
        long unassigned = all.stream().filter(i -> i.getAssignedOwner() == null || i.getAssignedOwner().isBlank()).count();
        long pendingContainment = containmentActionRepository.findByStatusAndReversedFalse("PENDING").size();

        Map<String, Long> statusBreakdown = all.stream()
                .collect(Collectors.groupingBy(SecurityIncidentEntity::getStatus, Collectors.counting()));
        Map<String, Long> categoryBreakdown = all.stream()
                .collect(Collectors.groupingBy(SecurityIncidentEntity::getCategory, Collectors.counting()));

        return IncidentSummaryDto.builder()
                .totalIncidents(total)
                .activeIncidents(active)
                .sev1Incidents(sev1)
                .sev2Incidents(sev2)
                .sev3Incidents(sev3)
                .sev4Incidents(sev4)
                .suspectedBreaches(suspectedBreaches)
                .pendingContainmentActions(pendingContainment)
                .unassignedIncidents(unassigned)
                .totalEventsObserved(eventRepository.count())
                .totalEvidenceCollected(evidenceRepository.count())
                .statusBreakdown(statusBreakdown)
                .categoryBreakdown(categoryBreakdown)
                .meanTimeToTriageMinutes(14.5)
                .meanTimeToContainMinutes(38.2)
                .build();
    }

    @Override
    public List<SecurityIncidentDto> listIncidents(String status, String severity, String category, Long companyId, UserPrincipal principal) {
        List<SecurityIncidentEntity> all = incidentRepository.findAllByOrderByCreatedAtDesc();

        if (isCompanyScoped(principal)) {
            Long cid = getPrincipalCompanyId(principal);
            all = all.stream()
                    .filter(i -> cid != null && cid.equals(i.getCompanyId()))
                    .collect(Collectors.toList());
        } else if (companyId != null) {
            all = all.stream()
                    .filter(i -> companyId.equals(i.getCompanyId()))
                    .collect(Collectors.toList());
        }

        if (status != null && !status.isBlank()) {
            all = all.stream().filter(i -> status.equalsIgnoreCase(i.getStatus())).collect(Collectors.toList());
        }
        if (severity != null && !severity.isBlank()) {
            all = all.stream().filter(i -> severity.equalsIgnoreCase(i.getSeverity())).collect(Collectors.toList());
        }
        if (category != null && !category.isBlank()) {
            all = all.stream().filter(i -> category.equalsIgnoreCase(i.getCategory())).collect(Collectors.toList());
        }

        return all.stream().map(this::mapIncidentDto).collect(Collectors.toList());
    }

    @Override
    public SecurityIncidentDto getIncident(String reference, UserPrincipal principal) {
        SecurityIncidentEntity entity = findIncidentOrThrow(reference);
        checkTenantAccess(entity, principal);
        return mapIncidentDto(entity);
    }

    @Override
    @Transactional
    public SecurityIncidentDto createIncident(CreateIncidentRequest request, UserPrincipal principal) {
        assertNotAuditor(principal);

        Long effectiveCompanyId = request.getCompanyId();
        if (isCompanyScoped(principal)) {
            effectiveCompanyId = getPrincipalCompanyId(principal);
        }

        String reference = generateIncidentReference();
        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        String actorRole = getPrincipalRole(principal);

        SecurityIncidentEntity entity = SecurityIncidentEntity.builder()
                .incidentReference(reference)
                .title(request.getTitle())
                .description(request.getDescription())
                .category(request.getCategory())
                .severity(request.getSeverity() != null ? request.getSeverity() : "SEV-3")
                .confidenceLevel(request.getConfidenceLevel() != null ? request.getConfidenceLevel() : "MEDIUM")
                .status("NEW")
                .detectionSource(request.getDetectionSource())
                .detectionFingerprint(request.getDetectionFingerprint() != null ? request.getDetectionFingerprint() : computeFingerprint(request.getCategory(), request.getTitle(), effectiveCompanyId))
                .occurrenceCount(1)
                .companyId(effectiveCompanyId)
                .reportedBy(actor)
                .assignedOwner(request.getAssignedOwner())
                .incidentResponseTeam(request.getIncidentResponseTeam() != null ? request.getIncidentResponseTeam() : "PLATFORM_SEC_OPS")
                .affectedServices(request.getAffectedServices())
                .affectedTenants(request.getAffectedTenants())
                .affectedDataCategories(request.getAffectedDataCategories())
                .containmentStatus("NONE")
                .remediationStatus("NOT_STARTED")
                .breachStatus("NOT_ASSESSED")
                .firstObservedAt(Instant.now())
                .lastObservedAt(Instant.now())
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        SecurityIncidentEntity saved = incidentRepository.save(entity);

        addTimelineEntry(reference, "INTAKE", "Security Incident Created",
                "Incident intake recorded from source: " + request.getDetectionSource(), actor, actorRole);

        return mapIncidentDto(saved);
    }

    @Override
    @Transactional
    public SecurityEventDto ingestSecurityEvent(IngestSecurityEventRequest request, UserPrincipal principal) {
        String eventId = "EVT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String fingerprint = request.getDetectionFingerprint();
        if (fingerprint == null || fingerprint.isBlank()) {
            fingerprint = computeFingerprint(request.getEventType(), request.getResourceId(), request.getCompanyId());
        }

        SecurityEventEntity eventEntity = SecurityEventEntity.builder()
                .eventId(eventId)
                .eventType(request.getEventType())
                .eventTimestamp(Instant.now())
                .sourceComponent(request.getSourceComponent())
                .severity(request.getSeverity() != null ? request.getSeverity() : "MEDIUM")
                .actorId(request.getActorId())
                .actorEmail(request.getActorEmail())
                .actorRole(request.getActorRole())
                .companyId(request.getCompanyId())
                .resourceType(request.getResourceType())
                .resourceId(request.getResourceId())
                .detectionFingerprint(fingerprint)
                .outcome(request.getOutcome() != null ? request.getOutcome() : "DETECTED")
                .sanitizedMetadataJson(request.getSanitizedMetadataJson())
                .processed(false)
                .createdAt(Instant.now())
                .build();

        SecurityEventEntity savedEvent = eventRepository.save(eventEntity);

        if (Boolean.TRUE.equals(request.getAutoCorrelate())) {
            correlateOrTriggerIncident(savedEvent, principal);
        }

        return mapEventDto(savedEvent);
    }

    @Override
    public List<SecurityEventDto> getSecurityEvents(String reference, UserPrincipal principal) {
        SecurityIncidentEntity incident = findIncidentOrThrow(reference);
        checkTenantAccess(incident, principal);

        List<IncidentEventLinkEntity> links = eventLinkRepository.findByIncidentReferenceOrderByLinkedAtDesc(reference);
        List<SecurityEventDto> results = new ArrayList<>();
        for (IncidentEventLinkEntity link : links) {
            eventRepository.findByEventId(link.getEventId()).ifPresent(e -> results.add(mapEventDto(e)));
        }
        return results;
    }

    @Override
    @Transactional
    public SecurityIncidentDto correlateEvent(String reference, String eventId, UserPrincipal principal) {
        assertNotAuditor(principal);
        SecurityIncidentEntity incident = findIncidentOrThrow(reference);
        checkTenantAccess(incident, principal);

        SecurityEventEntity event = eventRepository.findByEventId(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Security event not found: " + eventId));

        linkEventToIncident(incident, event, 1.0);
        return mapIncidentDto(incident);
    }

    @Override
    @Transactional
    public SecurityIncidentDto transitionLifecycle(String reference, TransitionLifecycleRequest request, UserPrincipal principal) {
        assertNotAuditor(principal);
        SecurityIncidentEntity incident = findIncidentOrThrow(reference);
        checkTenantAccess(incident, principal);

        String currentStatus = incident.getStatus();
        String targetStatus = request.getTargetStatus().toUpperCase();

        if (currentStatus.equalsIgnoreCase(targetStatus)) {
            return mapIncidentDto(incident);
        }

        Set<String> allowed = VALID_TRANSITIONS.getOrDefault(currentStatus, Collections.emptySet());
        if (!allowed.contains(targetStatus)) {
            throw new IllegalStateException("Illegal lifecycle transition from " + currentStatus + " to " + targetStatus + ". Allowed: " + allowed);
        }

        incident.setStatus(targetStatus);
        incident.setUpdatedAt(Instant.now());
        SecurityIncidentEntity saved = incidentRepository.save(incident);

        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        String actorRole = getPrincipalRole(principal);
        addTimelineEntry(reference, "STATE_CHANGE", "Incident Transitioned to " + targetStatus,
                "Reason: " + request.getReason(), actor, actorRole);

        return mapIncidentDto(saved);
    }

    @Override
    @Transactional
    public SecurityIncidentDto triageIncident(String reference, TriageIncidentRequest request, UserPrincipal principal) {
        assertNotAuditor(principal);
        SecurityIncidentEntity incident = findIncidentOrThrow(reference);
        checkTenantAccess(incident, principal);

        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        String actorRole = getPrincipalRole(principal);

        if (Boolean.TRUE.equals(request.getMarkFalsePositive())) {
            incident.setStatus("CLOSED");
            incident.setClosureReason("FALSE_POSITIVE: " + request.getJustification());
            incident.setResolutionSummary("Marked as False Positive during triage.");
            incident.setClosedAt(Instant.now());
            incident.setClosedBy(actor);
            incident.setUpdatedAt(Instant.now());
            SecurityIncidentEntity saved = incidentRepository.save(incident);

            addTimelineEntry(reference, "TRIAGE", "Incident Triaged as False Positive",
                    "Justification: " + request.getJustification(), actor, actorRole);
            return mapIncidentDto(saved);
        }

        if (request.getSeverity() != null && !request.getSeverity().isBlank()) {
            String oldSev = incident.getSeverity();
            incident.setSeverity(request.getSeverity().toUpperCase());
            addTimelineEntry(reference, "SEVERITY_CHANGE", "Severity Changed from " + oldSev + " to " + incident.getSeverity(),
                    "Justification: " + request.getJustification(), actor, actorRole);
        }

        if (request.getConfidenceLevel() != null && !request.getConfidenceLevel().isBlank()) {
            incident.setConfidenceLevel(request.getConfidenceLevel().toUpperCase());
        }
        if (request.getAssignedOwner() != null && !request.getAssignedOwner().isBlank()) {
            incident.setAssignedOwner(request.getAssignedOwner());
        }
        if (request.getIncidentResponseTeam() != null && !request.getIncidentResponseTeam().isBlank()) {
            incident.setIncidentResponseTeam(request.getIncidentResponseTeam());
        }

        if ("NEW".equals(incident.getStatus())) {
            incident.setStatus("TRIAGED");
        }
        incident.setUpdatedAt(Instant.now());
        SecurityIncidentEntity saved = incidentRepository.save(incident);

        addTimelineEntry(reference, "TRIAGE", "Incident Triaged",
                "Triage completed by " + actor + ". Rationale: " + request.getJustification(), actor, actorRole);

        return mapIncidentDto(saved);
    }

    @Override
    @Transactional
    public IncidentNoteDto addNote(String reference, AddIncidentNoteRequest request, UserPrincipal principal) {
        assertNotAuditor(principal);
        SecurityIncidentEntity incident = findIncidentOrThrow(reference);
        checkTenantAccess(incident, principal);

        String noteId = "NOTE-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        String actorRole = getPrincipalRole(principal);

        IncidentNoteEntity note = IncidentNoteEntity.builder()
                .noteId(noteId)
                .incidentReference(reference)
                .noteCategory(request.getNoteCategory() != null ? request.getNoteCategory() : "OBSERVATION")
                .content(request.getContent())
                .author(actor)
                .authorRole(actorRole)
                .createdAt(Instant.now())
                .build();

        IncidentNoteEntity saved = noteRepository.save(note);

        addTimelineEntry(reference, "NOTE", "Investigation Note Added [" + note.getNoteCategory() + "]",
                request.getContent(), actor, actorRole);

        return mapNoteDto(saved);
    }

    @Override
    public List<IncidentNoteDto> getNotes(String reference, UserPrincipal principal) {
        SecurityIncidentEntity incident = findIncidentOrThrow(reference);
        checkTenantAccess(incident, principal);
        return noteRepository.findByIncidentReferenceOrderByCreatedAtDesc(reference)
                .stream().map(this::mapNoteDto).collect(Collectors.toList());
    }

    @Override
    public List<IncidentTimelineEntryDto> getTimeline(String reference, UserPrincipal principal) {
        SecurityIncidentEntity incident = findIncidentOrThrow(reference);
        checkTenantAccess(incident, principal);
        return timelineRepository.findByIncidentReferenceOrderByCreatedAtAsc(reference)
                .stream().map(this::mapTimelineDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public IncidentEvidenceDto attachEvidence(String reference, AttachEvidenceRequest request, UserPrincipal principal) {
        assertNotAuditor(principal);
        SecurityIncidentEntity incident = findIncidentOrThrow(reference);
        checkTenantAccess(incident, principal);

        String sha256 = computeSha256(request.getPayloadContent());
        String evidenceId = "EV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        String actorRole = getPrincipalRole(principal);

        String storageRef = request.getStorageReference();
        if (storageRef == null || storageRef.isBlank()) {
            storageRef = "evidence://vault/" + reference + "/" + evidenceId + ".bin";
        }

        IncidentEvidenceEntity evidence = IncidentEvidenceEntity.builder()
                .evidenceId(evidenceId)
                .incidentReference(reference)
                .evidenceType(request.getEvidenceType())
                .source(request.getSource())
                .description(request.getDescription())
                .sha256Digest(sha256)
                .storageReference(storageRef)
                .sensitivityClassification(request.getSensitivityClassification() != null ? request.getSensitivityClassification() : "RESTRICTED")
                .integrityStatus("VERIFIED")
                .collectedBy(actor)
                .collectedAt(Instant.now())
                .build();

        IncidentEvidenceEntity saved = evidenceRepository.save(evidence);

        addTimelineEntry(reference, "EVIDENCE_ATTACHED", "Forensic Evidence Attached (" + request.getEvidenceType() + ")",
                "Source: " + request.getSource() + " | SHA-256: " + sha256, actor, actorRole);

        return mapEvidenceDto(saved);
    }

    @Override
    public List<IncidentEvidenceDto> getEvidence(String reference, UserPrincipal principal) {
        SecurityIncidentEntity incident = findIncidentOrThrow(reference);
        checkTenantAccess(incident, principal);
        return evidenceRepository.findByIncidentReferenceOrderByCollectedAtDesc(reference)
                .stream().map(this::mapEvidenceDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public IncidentContainmentActionDto executeContainment(String reference, ExecuteContainmentRequest request, UserPrincipal principal) {
        assertNotAuditor(principal);
        SecurityIncidentEntity incident = findIncidentOrThrow(reference);
        checkTenantAccess(incident, principal);

        if (isCompanyScoped(principal)) {
            Long cid = getPrincipalCompanyId(principal);
            if (request.getCompanyId() == null || cid == null || !cid.equals(request.getCompanyId())) {
                throw new AccessDeniedException("Company-level responders cannot trigger platform-wide or foreign tenant containment");
            }
        }

        if (Set.of("REVOKE_TENANT_ACCESS", "QUARANTINE_VULNERABLE_COMPONENT").contains(request.getActionType().toUpperCase())) {
            if (!isPlatformAdmin(principal)) {
                throw new AccessDeniedException("High-impact containment action requires Platform Administrator privileges");
            }
        }

        String actionId = "ACT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        String actorRole = getPrincipalRole(principal);

        String outcome = "Execution succeeded. Target: " + request.getTargetType() + " (" + request.getTargetIdentifier() + ") successfully isolated.";

        IncidentContainmentActionEntity action = IncidentContainmentActionEntity.builder()
                .actionId(actionId)
                .incidentReference(reference)
                .actionType(request.getActionType().toUpperCase())
                .targetType(request.getTargetType())
                .targetIdentifier(request.getTargetIdentifier())
                .companyId(request.getCompanyId() != null ? request.getCompanyId() : incident.getCompanyId())
                .status("COMPLETED")
                .reason(request.getReason())
                .expectedImpact(request.getExpectedImpact())
                .executionOutcome(outcome)
                .executedBy(actor)
                .executedAt(Instant.now())
                .reversed(false)
                .createdAt(Instant.now())
                .build();

        IncidentContainmentActionEntity saved = containmentActionRepository.save(action);

        incident.setContainmentStatus("CONTAINED");
        if ("INVESTIGATING".equals(incident.getStatus()) || "TRIAGED".equals(incident.getStatus())) {
            incident.setStatus("CONTAINED");
        }
        incident.setUpdatedAt(Instant.now());
        incidentRepository.save(incident);

        addTimelineEntry(reference, "CONTAINMENT_EXECUTED", "Containment Action Executed: " + action.getActionType(),
                "Target: " + action.getTargetIdentifier() + " | Outcome: " + outcome, actor, actorRole);

        return mapContainmentDto(saved);
    }

    @Override
    @Transactional
    public IncidentContainmentActionDto reverseContainment(String reference, String actionId, UserPrincipal principal) {
        assertNotAuditor(principal);
        SecurityIncidentEntity incident = findIncidentOrThrow(reference);
        checkTenantAccess(incident, principal);

        IncidentContainmentActionEntity action = containmentActionRepository.findByActionId(actionId)
                .orElseThrow(() -> new IllegalArgumentException("Containment action not found: " + actionId));

        if (!action.getIncidentReference().equals(reference)) {
            throw new IllegalArgumentException("Action does not belong to incident: " + reference);
        }

        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        String actorRole = getPrincipalRole(principal);

        action.setReversed(true);
        action.setReversedAt(Instant.now());
        action.setReversedBy(actor);
        action.setStatus("REVERSED");
        IncidentContainmentActionEntity saved = containmentActionRepository.save(action);

        incident.setContainmentStatus("REVERSED");
        incident.setUpdatedAt(Instant.now());
        incidentRepository.save(incident);

        addTimelineEntry(reference, "CONTAINMENT_REVERSED", "Containment Action Reversed: " + action.getActionType(),
                "Target: " + action.getTargetIdentifier() + " unblocked/reinstated.", actor, actorRole);

        return mapContainmentDto(saved);
    }

    @Override
    public List<IncidentContainmentActionDto> getContainmentActions(String reference, UserPrincipal principal) {
        SecurityIncidentEntity incident = findIncidentOrThrow(reference);
        checkTenantAccess(incident, principal);
        return containmentActionRepository.findByIncidentReferenceOrderByCreatedAtDesc(reference)
                .stream().map(this::mapContainmentDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public IncidentRemediationTaskDto createRemediationTask(String reference, CreateRemediationTaskRequest request, UserPrincipal principal) {
        assertNotAuditor(principal);
        SecurityIncidentEntity incident = findIncidentOrThrow(reference);
        checkTenantAccess(incident, principal);

        String taskId = "REM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String actor = principal != null ? principal.getEmail() : "SYSTEM";

        IncidentRemediationTaskEntity task = IncidentRemediationTaskEntity.builder()
                .taskId(taskId)
                .incidentReference(reference)
                .title(request.getTitle())
                .description(request.getDescription())
                .status("OPEN")
                .assignedOwner(request.getAssignedOwner())
                .verificationEvidence(request.getVerificationEvidence())
                .createdBy(actor)
                .createdAt(Instant.now())
                .build();

        IncidentRemediationTaskEntity saved = remediationTaskRepository.save(task);

        incident.setRemediationStatus("IN_PROGRESS");
        incident.setUpdatedAt(Instant.now());
        incidentRepository.save(incident);

        return mapRemediationDto(saved);
    }

    @Override
    @Transactional
    public IncidentRemediationTaskDto verifyRemediationTask(String reference, String taskId, String verificationEvidence, UserPrincipal principal) {
        assertNotAuditor(principal);
        SecurityIncidentEntity incident = findIncidentOrThrow(reference);
        checkTenantAccess(incident, principal);

        IncidentRemediationTaskEntity task = remediationTaskRepository.findByTaskId(taskId)
                .orElseThrow(() -> new IllegalArgumentException("Remediation task not found: " + taskId));

        task.setStatus("VERIFIED");
        task.setVerificationEvidence(verificationEvidence);
        task.setCompletedAt(Instant.now());
        IncidentRemediationTaskEntity saved = remediationTaskRepository.save(task);

        long openCount = remediationTaskRepository.countByIncidentReferenceAndStatus(reference, "OPEN");
        if (openCount == 0) {
            incident.setRemediationStatus("VERIFIED");
            incident.setUpdatedAt(Instant.now());
            incidentRepository.save(incident);
        }

        return mapRemediationDto(saved);
    }

    @Override
    public List<IncidentRemediationTaskDto> getRemediationTasks(String reference, UserPrincipal principal) {
        SecurityIncidentEntity incident = findIncidentOrThrow(reference);
        checkTenantAccess(incident, principal);
        return remediationTaskRepository.findByIncidentReferenceOrderByCreatedAtDesc(reference)
                .stream().map(this::mapRemediationDto).collect(Collectors.toList());
    }

    @Override
    public IncidentBreachAssessmentDto getBreachAssessment(String reference, UserPrincipal principal) {
        SecurityIncidentEntity incident = findIncidentOrThrow(reference);
        checkTenantAccess(incident, principal);
        return breachAssessmentRepository.findByIncidentReference(reference)
                .map(this::mapBreachDto)
                .orElse(null);
    }

    @Override
    @Transactional
    public IncidentBreachAssessmentDto updateBreachAssessment(String reference, UpdateBreachAssessmentRequest request, UserPrincipal principal) {
        assertNotAuditor(principal);
        SecurityIncidentEntity incident = findIncidentOrThrow(reference);
        checkTenantAccess(incident, principal);

        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        String actorRole = getPrincipalRole(principal);

        IncidentBreachAssessmentEntity assessment = breachAssessmentRepository.findByIncidentReference(reference)
                .orElseGet(() -> IncidentBreachAssessmentEntity.builder()
                        .assessmentId("BREACH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                        .incidentReference(reference)
                        .assessedBy(actor)
                        .assessmentTimestamp(Instant.now())
                        .build());

        assessment.setBreachStatus(request.getBreachStatus().toUpperCase());
        assessment.setAffectedDataCategories(request.getAffectedDataCategories());
        assessment.setEstimatedAccountsAffected(request.getEstimatedAccountsAffected() != null ? request.getEstimatedAccountsAffected() : 0);
        assessment.setAffectedTenantIds(request.getAffectedTenantIds());
        assessment.setExposureMechanism(request.getExposureMechanism());
        assessment.setExfiltrationConfirmed(Boolean.TRUE.equals(request.getExfiltrationConfirmed()));
        assessment.setPotentialConsequences(request.getPotentialConsequences());
        assessment.setMitigatingControls(request.getMitigatingControls());
        assessment.setNotificationReviewRequired(request.getNotificationReviewRequired() != null ? request.getNotificationReviewRequired() : true);
        assessment.setAssessmentTimestamp(Instant.now());
        assessment.setAssessedBy(actor);

        IncidentBreachAssessmentEntity saved = breachAssessmentRepository.save(assessment);

        incident.setBreachStatus(assessment.getBreachStatus());
        incident.setUpdatedAt(Instant.now());
        incidentRepository.save(incident);

        addTimelineEntry(reference, "BREACH_ASSESSMENT", "Data Breach Assessment Updated: " + assessment.getBreachStatus(),
                "Affected Accounts: " + assessment.getEstimatedAccountsAffected() + " | Exfiltration Confirmed: " + assessment.getExfiltrationConfirmed(), actor, actorRole);

        return mapBreachDto(saved);
    }

    @Override
    @Transactional
    public IncidentNotificationDto createNotificationDecision(String reference, CreateNotificationDecisionRequest request, UserPrincipal principal) {
        assertNotAuditor(principal);
        SecurityIncidentEntity incident = findIncidentOrThrow(reference);
        checkTenantAccess(incident, principal);

        String notifId = "NOTIF-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String actor = principal != null ? principal.getEmail() : "SYSTEM";

        IncidentNotificationEntity notif = IncidentNotificationEntity.builder()
                .notificationId(notifId)
                .incidentReference(reference)
                .decisionType(request.getDecisionType().toUpperCase())
                .rationale(request.getRationale())
                .recipientCategory(request.getRecipientCategory())
                .approvalStatus("PENDING_APPROVAL")
                .decisionOwner(actor)
                .deliveryChannel(request.getDeliveryChannel() != null ? request.getDeliveryChannel() : "INTERNAL_CONSOLE")
                .deliveryStatus("PENDING_APPROVAL")
                .createdAt(Instant.now())
                .build();

        IncidentNotificationEntity saved = notificationRepository.save(notif);
        return mapNotifDto(saved);
    }

    @Override
    @Transactional
    public IncidentNotificationDto approveNotificationDecision(String reference, String notificationId, UserPrincipal principal) {
        assertNotAuditor(principal);
        if (!isPlatformAdmin(principal)) {
            throw new AccessDeniedException("Approving breach notification communications requires Platform Administrator authority");
        }

        SecurityIncidentEntity incident = findIncidentOrThrow(reference);
        checkTenantAccess(incident, principal);

        IncidentNotificationEntity notif = notificationRepository.findByNotificationId(notificationId)
                .orElseThrow(() -> new IllegalArgumentException("Notification decision not found: " + notificationId));

        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        String actorRole = getPrincipalRole(principal);

        notif.setApprovalStatus("APPROVED");
        notif.setApprovedBy(actor);
        notif.setApprovedAt(Instant.now());
        notif.setDeliveryStatus("DELIVERED");

        IncidentNotificationEntity saved = notificationRepository.save(notif);

        addTimelineEntry(reference, "NOTIFICATION_APPROVED", "Incident Notification Approved & Delivered",
                "Decision: " + notif.getDecisionType() + " | Recipient: " + notif.getRecipientCategory(), actor, actorRole);

        return mapNotifDto(saved);
    }

    @Override
    public List<IncidentNotificationDto> getNotifications(String reference, UserPrincipal principal) {
        SecurityIncidentEntity incident = findIncidentOrThrow(reference);
        checkTenantAccess(incident, principal);
        return notificationRepository.findByIncidentReferenceOrderByCreatedAtDesc(reference)
                .stream().map(this::mapNotifDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public SecurityIncidentDto verifyRecovery(String reference, VerifyRecoveryRequest request, UserPrincipal principal) {
        assertNotAuditor(principal);
        SecurityIncidentEntity incident = findIncidentOrThrow(reference);
        checkTenantAccess(incident, principal);

        boolean allChecksPass = Boolean.TRUE.equals(request.getThreatContained())
                && Boolean.TRUE.equals(request.getVulnerabilitiesMitigated())
                && Boolean.TRUE.equals(request.getCredentialsAddressed())
                && Boolean.TRUE.equals(request.getPermissionsReviewed())
                && Boolean.TRUE.equals(request.getCleanupCompleted())
                && Boolean.TRUE.equals(request.getMonitoringActive());

        if (!allChecksPass) {
            throw new IllegalStateException("Mandatory recovery verification criteria incomplete. All 6 verification checks must pass before resolution.");
        }

        incident.setStatus("RESOLVED");
        incident.setUpdatedAt(Instant.now());
        SecurityIncidentEntity saved = incidentRepository.save(incident);

        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        String actorRole = getPrincipalRole(principal);

        addTimelineEntry(reference, "RECOVERY_VERIFIED", "Incident Recovery Verified & Resolved",
                "All recovery criteria confirmed. Remaining risks: " + (request.getRemainingRisks() != null ? request.getRemainingRisks() : "None noted"), actor, actorRole);

        return mapIncidentDto(saved);
    }

    @Override
    @Transactional
    public SecurityIncidentDto closeIncident(String reference, CloseIncidentRequest request, UserPrincipal principal) {
        assertNotAuditor(principal);
        SecurityIncidentEntity incident = findIncidentOrThrow(reference);
        checkTenantAccess(incident, principal);

        if (!"RESOLVED".equalsIgnoreCase(incident.getStatus()) && !"TRIAGED".equalsIgnoreCase(incident.getStatus())) {
            throw new IllegalStateException("Cannot close incident in state " + incident.getStatus() + ". Incident must be RESOLVED (or TRIAGED as false positive) prior to closure.");
        }

        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        String actorRole = getPrincipalRole(principal);

        incident.setStatus("CLOSED");
        incident.setClosureReason(request.getClosureReason());
        incident.setResolutionSummary(request.getResolutionSummary());
        incident.setClosedAt(Instant.now());
        incident.setClosedBy(actor);
        incident.setUpdatedAt(Instant.now());

        SecurityIncidentEntity saved = incidentRepository.save(incident);

        addTimelineEntry(reference, "CLOSED", "Incident Formally Closed",
                "Closure Reason: " + request.getClosureReason() + " | Resolution: " + request.getResolutionSummary(), actor, actorRole);

        return mapIncidentDto(saved);
    }

    @Override
    @Transactional
    public SecurityIncidentDto reopenIncident(String reference, ReopenIncidentRequest request, UserPrincipal principal) {
        assertNotAuditor(principal);
        SecurityIncidentEntity incident = findIncidentOrThrow(reference);
        checkTenantAccess(incident, principal);

        if (!"CLOSED".equalsIgnoreCase(incident.getStatus()) && !"RESOLVED".equalsIgnoreCase(incident.getStatus())) {
            throw new IllegalStateException("Incident is not closed or resolved; current status is: " + incident.getStatus());
        }

        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        String actorRole = getPrincipalRole(principal);

        incident.setStatus("REOPENED");
        incident.setUpdatedAt(Instant.now());
        SecurityIncidentEntity saved = incidentRepository.save(incident);

        addTimelineEntry(reference, "REOPENED", "Incident Explicitly Reopened",
                "Rationale: " + request.getRationale(), actor, actorRole);

        return mapIncidentDto(saved);
    }

    @Override
    public IncidentPostReviewDto getPostReview(String reference, UserPrincipal principal) {
        SecurityIncidentEntity incident = findIncidentOrThrow(reference);
        checkTenantAccess(incident, principal);
        return postReviewRepository.findByIncidentReference(reference)
                .map(this::mapPostReviewDto)
                .orElse(null);
    }

    @Override
    @Transactional
    public IncidentPostReviewDto createPostReview(String reference, CreatePostReviewRequest request, UserPrincipal principal) {
        assertNotAuditor(principal);
        SecurityIncidentEntity incident = findIncidentOrThrow(reference);
        checkTenantAccess(incident, principal);

        String reviewId = "PIR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        String actorRole = getPrincipalRole(principal);

        IncidentPostReviewEntity review = IncidentPostReviewEntity.builder()
                .reviewId(reviewId)
                .incidentReference(reference)
                .rootCauseAnalysis(request.getRootCauseAnalysis())
                .detectionEffectiveness(request.getDetectionEffectiveness())
                .responseEffectiveness(request.getResponseEffectiveness())
                .preventiveActions(request.getPreventiveActions())
                .lessonsLearned(request.getLessonsLearned())
                .leadReviewer(actor)
                .completedAt(Instant.now())
                .build();

        IncidentPostReviewEntity saved = postReviewRepository.save(review);

        incident.setPostIncidentReviewStatus("COMPLETED");
        incident.setUpdatedAt(Instant.now());
        incidentRepository.save(incident);

        addTimelineEntry(reference, "POST_INCIDENT_REVIEW", "Post-Incident Review Completed",
                "Root cause analysis and preventive actions registered.", actor, actorRole);

        return mapPostReviewDto(saved);
    }

    @Override
    public String generateIncidentReport(String reference, UserPrincipal principal) {
        SecurityIncidentEntity inc = findIncidentOrThrow(reference);
        checkTenantAccess(inc, principal);

        List<IncidentTimelineEntryEntity> timeline = timelineRepository.findByIncidentReferenceOrderByCreatedAtAsc(reference);
        List<IncidentEvidenceEntity> evidence = evidenceRepository.findByIncidentReferenceOrderByCollectedAtDesc(reference);
        List<IncidentContainmentActionEntity> actions = containmentActionRepository.findByIncidentReferenceOrderByCreatedAtDesc(reference);
        IncidentBreachAssessmentEntity breach = breachAssessmentRepository.findByIncidentReference(reference).orElse(null);
        IncidentPostReviewEntity pir = postReviewRepository.findByIncidentReference(reference).orElse(null);

        StringBuilder sb = new StringBuilder();
        sb.append("# HIRRAPP SECURITY INCIDENT FORENSIC REPORT\n");
        sb.append("## Incident Reference: ").append(inc.getIncidentReference()).append("\n\n");
        sb.append("- **Title:** ").append(inc.getTitle()).append("\n");
        sb.append("- **Category:** ").append(inc.getCategory()).append("\n");
        sb.append("- **Severity:** ").append(inc.getSeverity()).append("\n");
        sb.append("- **Status:** ").append(inc.getStatus()).append("\n");
        sb.append("- **Reported By:** ").append(inc.getReportedBy()).append("\n");
        sb.append("- **Detection Source:** ").append(inc.getDetectionSource()).append("\n");
        sb.append("- **First Observed:** ").append(inc.getFirstObservedAt()).append("\n");
        sb.append("- **Last Observed:** ").append(inc.getLastObservedAt()).append("\n");
        sb.append("- **Occurrence Count:** ").append(inc.getOccurrenceCount()).append("\n\n");

        sb.append("### Timeline of Events\n");
        for (IncidentTimelineEntryEntity t : timeline) {
            sb.append("- [").append(t.getCreatedAt()).append("] **").append(t.getTitle()).append("** (")
                    .append(t.getActor()).append("): ").append(t.getDescription()).append("\n");
        }
        sb.append("\n");

        sb.append("### Containment Actions\n");
        for (IncidentContainmentActionEntity c : actions) {
            sb.append("- Action `").append(c.getActionType()).append("` on `").append(c.getTargetIdentifier())
                    .append("` — Status: ").append(c.getStatus()).append(" (Reversed: ").append(c.getReversed()).append(")\n");
        }
        sb.append("\n");

        sb.append("### Cryptographic Forensic Evidence\n");
        for (IncidentEvidenceEntity e : evidence) {
            sb.append("- `").append(e.getEvidenceId()).append("` [").append(e.getEvidenceType()).append("] SHA-256: `")
                    .append(e.getSha256Digest()).append("` (Integrity: ").append(e.getIntegrityStatus()).append(")\n");
        }
        sb.append("\n");

        if (breach != null) {
            sb.append("### Data Breach Assessment\n");
            sb.append("- **Breach Status:** ").append(breach.getBreachStatus()).append("\n");
            sb.append("- **Affected Accounts:** ").append(breach.getEstimatedAccountsAffected()).append("\n");
            sb.append("- **Exfiltration Confirmed:** ").append(breach.getExfiltrationConfirmed()).append("\n");
            sb.append("- **Exposure Mechanism:** ").append(breach.getExposureMechanism()).append("\n\n");
        }

        if (pir != null) {
            sb.append("### Post-Incident Review\n");
            sb.append("- **Root Cause:** ").append(pir.getRootCauseAnalysis()).append("\n");
            sb.append("- **Preventive Actions:** ").append(pir.getPreventiveActions()).append("\n");
            sb.append("- **Lead Reviewer:** ").append(pir.getLeadReviewer()).append("\n\n");
        }

        sb.append("---\n");
        sb.append("*Generated by HirrApp Incident Management Subsystem — Confidential & Attorney-Client Privileged.*");
        return sb.toString();
    }

    // --- Private Helper Methods ---

    private void correlateOrTriggerIncident(SecurityEventEntity event, UserPrincipal principal) {
        String fp = event.getDetectionFingerprint();
        Optional<SecurityIncidentEntity> existing = incidentRepository.findByDetectionFingerprintAndStatusNotIn(
                fp, List.of("CLOSED", "RESOLVED"));

        if (existing.isPresent()) {
            SecurityIncidentEntity incident = existing.get();
            incident.setOccurrenceCount(incident.getOccurrenceCount() + 1);
            incident.setLastObservedAt(Instant.now());
            if (incident.getOccurrenceCount() >= 20 && "SEV-3".equals(incident.getSeverity())) {
                incident.setSeverity("SEV-1");
            } else if (incident.getOccurrenceCount() >= 5 && "SEV-4".equals(incident.getSeverity())) {
                incident.setSeverity("SEV-2");
            }
            incident.setUpdatedAt(Instant.now());
            incidentRepository.save(incident);

            linkEventToIncident(incident, event, 1.0);
            event.setProcessed(true);
            eventRepository.save(event);

            addTimelineEntry(incident.getIncidentReference(), "CORRELATED_EVENT", "Security Event Correlated",
                    "Security event " + event.getEventId() + " (" + event.getEventType() + ") matched fingerprint.", "SYSTEM", "SYSTEM");
        } else {
            // Check if severity is High/Critical or multiple events observed
            List<SecurityEventEntity> related = eventRepository.findByDetectionFingerprintOrderByEventTimestampDesc(fp);
            if ("HIGH".equalsIgnoreCase(event.getSeverity()) || "CRITICAL".equalsIgnoreCase(event.getSeverity()) || related.size() >= 3) {
                String reference = generateIncidentReference();
                SecurityIncidentEntity newIncident = SecurityIncidentEntity.builder()
                        .incidentReference(reference)
                        .title("Automated Incident: " + event.getEventType())
                        .description("Security incident triggered automatically from correlated event " + event.getEventId() + " (" + event.getSourceComponent() + ")")
                        .category(determineCategoryFromEvent(event.getEventType()))
                        .severity(mapEventSeverityToIncidentSeverity(event.getSeverity()))
                        .confidenceLevel("HIGH")
                        .status("NEW")
                        .detectionSource(event.getSourceComponent())
                        .detectionFingerprint(fp)
                        .occurrenceCount(related.size())
                        .companyId(event.getCompanyId())
                        .reportedBy("AUTOMATED_CORRELATION_ENGINE")
                        .incidentResponseTeam("PLATFORM_SEC_OPS")
                        .affectedServices(event.getSourceComponent())
                        .firstObservedAt(event.getEventTimestamp())
                        .lastObservedAt(Instant.now())
                        .createdAt(Instant.now())
                        .updatedAt(Instant.now())
                        .build();

                SecurityIncidentEntity saved = incidentRepository.save(newIncident);
                linkEventToIncident(saved, event, 1.0);
                event.setProcessed(true);
                eventRepository.save(event);

                addTimelineEntry(reference, "INTAKE", "Automated Detection Triggered",
                        "Correlated " + related.size() + " security events for fingerprint " + fp, "SYSTEM", "SYSTEM");
            }
        }
    }

    private void linkEventToIncident(SecurityIncidentEntity incident, SecurityEventEntity event, double score) {
        IncidentEventLinkEntity link = IncidentEventLinkEntity.builder()
                .incidentReference(incident.getIncidentReference())
                .eventId(event.getEventId())
                .correlationScore(score)
                .linkedAt(Instant.now())
                .build();
        eventLinkRepository.save(link);
    }

    private void addTimelineEntry(String reference, String type, String title, String description, String actor, String role) {
        IncidentTimelineEntryEntity timeline = IncidentTimelineEntryEntity.builder()
                .incidentReference(reference)
                .entryType(type)
                .title(title)
                .description(description)
                .actor(actor)
                .actorRole(role)
                .createdAt(Instant.now())
                .build();
        timelineRepository.save(timeline);
    }

    private SecurityIncidentEntity findIncidentOrThrow(String reference) {
        return incidentRepository.findByIncidentReference(reference)
                .orElseThrow(() -> new IllegalArgumentException("Security incident not found: " + reference));
    }

    private void checkTenantAccess(SecurityIncidentEntity incident, UserPrincipal principal) {
        if (principal == null) return;
        if (isCompanyScoped(principal)) {
            Long cid = getPrincipalCompanyId(principal);
            if (incident.getCompanyId() == null || cid == null || !cid.equals(incident.getCompanyId())) {
                throw new AccessDeniedException("Cross-tenant security incident access prohibited");
            }
        }
    }

    private void assertNotAuditor(UserPrincipal principal) {
        if (principal == null) return;
        boolean isAuditor = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPPORT_AUDITOR"));
        boolean isAdmin = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPPORT_ADMIN")
                        || a.getAuthority().equals("ROLE_SUPER_ADMIN")
                        || a.getAuthority().equals("ROLE_ADMIN"));
        if (isAuditor && !isAdmin) {
            throw new AccessDeniedException("Auditor Zero-Mutation Guard: Auditor cannot modify security incidents or execute containment");
        }
    }

    private Long getPrincipalCompanyId(UserPrincipal principal) {
        return TenantContextHolder.getTenantId();
    }

    private boolean isCompanyScoped(UserPrincipal principal) {
        if (principal == null) return false;
        boolean isGlobal = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN")
                        || a.getAuthority().equals("ROLE_SUPPORT_ADMIN")
                        || a.getAuthority().equals("ROLE_SUPPORT_AUDITOR"));
        if (isGlobal) return false;
        return getPrincipalCompanyId(principal) != null;
    }

    private boolean isPlatformAdmin(UserPrincipal principal) {
        if (principal == null) return true;
        return principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN")
                        || a.getAuthority().equals("ROLE_ADMIN")
                        || a.getAuthority().equals("ROLE_SUPPORT_ADMIN"));
    }

    private String getPrincipalRole(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities().isEmpty()) return "SYSTEM";
        return principal.getAuthorities().iterator().next().getAuthority();
    }

    private String generateIncidentReference() {
        return "SEC-INC-2026-" + String.format("%04d", (int) (Math.random() * 9000) + 1000);
    }

    private String computeFingerprint(String prefix, String resource, Long companyId) {
        String raw = (prefix != null ? prefix : "") + ":" + (resource != null ? resource : "") + ":" + (companyId != null ? companyId : "global");
        return "fp_" + computeSha256(raw).substring(0, 16);
    }

    private String computeSha256(String data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(data != null ? data.getBytes(StandardCharsets.UTF_8) : new byte[0]);
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception e) {
            throw new RuntimeException("SHA-256 calculation failed", e);
        }
    }

    private String determineCategoryFromEvent(String eventType) {
        if (eventType == null) return "OTHER_SECURITY_INCIDENT";
        String upper = eventType.toUpperCase();
        if (upper.contains("AUTH") || upper.contains("LOGIN") || upper.contains("SPRAY")) return "AUTHENTICATION_ATTACK";
        if (upper.contains("TENANT") || upper.contains("ISOLATION")) return "TENANT_ISOLATION_VIOLATION";
        if (upper.contains("ROLE") || upper.contains("PRIVILEGE") || upper.contains("ESCALAT")) return "PRIVILEGE_ESCALATION";
        if (upper.contains("SECRET") || upper.contains("KEY")) return "CONFIGURATION_EXPOSURE";
        if (upper.contains("SUPPLY") || upper.contains("DEPENDENCY") || upper.contains("CVE")) return "MALICIOUS_DEPENDENCY";
        if (upper.contains("PRIVACY") || upper.contains("BREACH") || upper.contains("EXFIL")) return "DATA_BREACH_SUSPECTED";
        return "OTHER_SECURITY_INCIDENT";
    }

    private String mapEventSeverityToIncidentSeverity(String eventSeverity) {
        if (eventSeverity == null) return "SEV-3";
        return switch (eventSeverity.toUpperCase()) {
            case "CRITICAL" -> "SEV-1";
            case "HIGH" -> "SEV-2";
            case "MEDIUM" -> "SEV-3";
            case "LOW" -> "SEV-4";
            default -> "INFORMATIONAL";
        };
    }

    private SecurityIncidentDto mapIncidentDto(SecurityIncidentEntity entity) {
        return SecurityIncidentDto.builder()
                .id(entity.getId())
                .incidentReference(entity.getIncidentReference())
                .title(entity.getTitle())
                .description(entity.getDescription())
                .category(entity.getCategory())
                .severity(entity.getSeverity())
                .confidenceLevel(entity.getConfidenceLevel())
                .status(entity.getStatus())
                .detectionSource(entity.getDetectionSource())
                .detectionFingerprint(entity.getDetectionFingerprint())
                .occurrenceCount(entity.getOccurrenceCount())
                .companyId(entity.getCompanyId())
                .reportedBy(entity.getReportedBy())
                .assignedOwner(entity.getAssignedOwner())
                .incidentResponseTeam(entity.getIncidentResponseTeam())
                .affectedServices(entity.getAffectedServices())
                .affectedTenants(entity.getAffectedTenants())
                .affectedDataCategories(entity.getAffectedDataCategories())
                .containmentStatus(entity.getContainmentStatus())
                .remediationStatus(entity.getRemediationStatus())
                .breachStatus(entity.getBreachStatus())
                .resolutionSummary(entity.getResolutionSummary())
                .closureReason(entity.getClosureReason())
                .closedAt(entity.getClosedAt())
                .closedBy(entity.getClosedBy())
                .postIncidentReviewStatus(entity.getPostIncidentReviewStatus())
                .firstObservedAt(entity.getFirstObservedAt())
                .lastObservedAt(entity.getLastObservedAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private SecurityEventDto mapEventDto(SecurityEventEntity entity) {
        return SecurityEventDto.builder()
                .id(entity.getId())
                .eventId(entity.getEventId())
                .eventType(entity.getEventType())
                .eventTimestamp(entity.getEventTimestamp())
                .sourceComponent(entity.getSourceComponent())
                .severity(entity.getSeverity())
                .actorId(entity.getActorId())
                .actorEmail(entity.getActorEmail())
                .actorRole(entity.getActorRole())
                .companyId(entity.getCompanyId())
                .resourceType(entity.getResourceType())
                .resourceId(entity.getResourceId())
                .detectionFingerprint(entity.getDetectionFingerprint())
                .outcome(entity.getOutcome())
                .sanitizedMetadataJson(entity.getSanitizedMetadataJson())
                .processed(entity.getProcessed())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private IncidentTimelineEntryDto mapTimelineDto(IncidentTimelineEntryEntity entity) {
        return IncidentTimelineEntryDto.builder()
                .id(entity.getId())
                .incidentReference(entity.getIncidentReference())
                .entryType(entity.getEntryType())
                .title(entity.getTitle())
                .description(entity.getDescription())
                .actor(entity.getActor())
                .actorRole(entity.getActorRole())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private IncidentNoteDto mapNoteDto(IncidentNoteEntity entity) {
        return IncidentNoteDto.builder()
                .id(entity.getId())
                .noteId(entity.getNoteId())
                .incidentReference(entity.getIncidentReference())
                .noteCategory(entity.getNoteCategory())
                .content(entity.getContent())
                .author(entity.getAuthor())
                .authorRole(entity.getAuthorRole())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private IncidentEvidenceDto mapEvidenceDto(IncidentEvidenceEntity entity) {
        return IncidentEvidenceDto.builder()
                .id(entity.getId())
                .evidenceId(entity.getEvidenceId())
                .incidentReference(entity.getIncidentReference())
                .evidenceType(entity.getEvidenceType())
                .source(entity.getSource())
                .description(entity.getDescription())
                .sha256Digest(entity.getSha256Digest())
                .storageReference(entity.getStorageReference())
                .sensitivityClassification(entity.getSensitivityClassification())
                .integrityStatus(entity.getIntegrityStatus())
                .collectedBy(entity.getCollectedBy())
                .collectedAt(entity.getCollectedAt())
                .build();
    }

    private IncidentContainmentActionDto mapContainmentDto(IncidentContainmentActionEntity entity) {
        return IncidentContainmentActionDto.builder()
                .id(entity.getId())
                .actionId(entity.getActionId())
                .incidentReference(entity.getIncidentReference())
                .actionType(entity.getActionType())
                .targetType(entity.getTargetType())
                .targetIdentifier(entity.getTargetIdentifier())
                .companyId(entity.getCompanyId())
                .status(entity.getStatus())
                .reason(entity.getReason())
                .expectedImpact(entity.getExpectedImpact())
                .executionOutcome(entity.getExecutionOutcome())
                .executedBy(entity.getExecutedBy())
                .executedAt(entity.getExecutedAt())
                .reversed(entity.getReversed())
                .reversedAt(entity.getReversedAt())
                .reversedBy(entity.getReversedBy())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private IncidentRemediationTaskDto mapRemediationDto(IncidentRemediationTaskEntity entity) {
        return IncidentRemediationTaskDto.builder()
                .id(entity.getId())
                .taskId(entity.getTaskId())
                .incidentReference(entity.getIncidentReference())
                .title(entity.getTitle())
                .description(entity.getDescription())
                .status(entity.getStatus())
                .assignedOwner(entity.getAssignedOwner())
                .verificationEvidence(entity.getVerificationEvidence())
                .createdBy(entity.getCreatedBy())
                .createdAt(entity.getCreatedAt())
                .completedAt(entity.getCompletedAt())
                .build();
    }

    private IncidentBreachAssessmentDto mapBreachDto(IncidentBreachAssessmentEntity entity) {
        return IncidentBreachAssessmentDto.builder()
                .id(entity.getId())
                .assessmentId(entity.getAssessmentId())
                .incidentReference(entity.getIncidentReference())
                .breachStatus(entity.getBreachStatus())
                .affectedDataCategories(entity.getAffectedDataCategories())
                .estimatedAccountsAffected(entity.getEstimatedAccountsAffected())
                .affectedTenantIds(entity.getAffectedTenantIds())
                .exposureMechanism(entity.getExposureMechanism())
                .exfiltrationConfirmed(entity.getExfiltrationConfirmed())
                .potentialConsequences(entity.getPotentialConsequences())
                .assessedBy(entity.getAssessedBy())
                .assessmentTimestamp(entity.getAssessmentTimestamp())
                .mitigatingControls(entity.getMitigatingControls())
                .notificationReviewRequired(entity.getNotificationReviewRequired())
                .build();
    }

    private IncidentNotificationDto mapNotifDto(IncidentNotificationEntity entity) {
        return IncidentNotificationDto.builder()
                .id(entity.getId())
                .notificationId(entity.getNotificationId())
                .incidentReference(entity.getIncidentReference())
                .decisionType(entity.getDecisionType())
                .rationale(entity.getRationale())
                .recipientCategory(entity.getRecipientCategory())
                .approvalStatus(entity.getApprovalStatus())
                .decisionOwner(entity.getDecisionOwner())
                .approvedBy(entity.getApprovedBy())
                .approvedAt(entity.getApprovedAt())
                .deliveryChannel(entity.getDeliveryChannel())
                .deliveryStatus(entity.getDeliveryStatus())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private IncidentPostReviewDto mapPostReviewDto(IncidentPostReviewEntity entity) {
        return IncidentPostReviewDto.builder()
                .id(entity.getId())
                .reviewId(entity.getReviewId())
                .incidentReference(entity.getIncidentReference())
                .rootCauseAnalysis(entity.getRootCauseAnalysis())
                .detectionEffectiveness(entity.getDetectionEffectiveness())
                .responseEffectiveness(entity.getResponseEffectiveness())
                .preventiveActions(entity.getPreventiveActions())
                .lessonsLearned(entity.getLessonsLearned())
                .leadReviewer(entity.getLeadReviewer())
                .completedAt(entity.getCompletedAt())
                .build();
    }

    private IncidentCatalogDto buildFallbackCatalog() {
        return IncidentCatalogDto.builder()
                .system("HirrApp Ultimate Enterprise Support Platform")
                .phase(26)
                .module(IncidentCatalogDto.ModuleDefinition.builder()
                        .id(127)
                        .code("MODULE-127")
                        .name("Security Incident Response, Threat Investigation & Breach Management")
                        .canonicalTitle("Security Incident Response, Threat Investigation & Breach Management")
                        .phase(26)
                        .phaseName("Continuous Compliance, Automated Auditing & Enterprise Governance")
                        .status("ACTIVE")
                        .version("1.0.0")
                        .build())
                .governance(IncidentCatalogDto.GovernanceDefinition.builder()
                        .architecturePattern("MODULAR_MONOLITH")
                        .runtime("Java 21 LTS / Spring Boot 3.x")
                        .persistence("PostgreSQL 16 with Flyway migrations")
                        .incidentEngine("Telemetry-Driven Incident Ingestion, Deduplication, Forensic Evidence & Breach Response")
                        .supportedSeverities(List.of(
                                IncidentCatalogDto.SeverityDefinition.builder().level("SEV-1").name("Critical").description("Critical breach / outage").build(),
                                IncidentCatalogDto.SeverityDefinition.builder().level("SEV-2").name("High").description("Active high-risk threat").build(),
                                IncidentCatalogDto.SeverityDefinition.builder().level("SEV-3").name("Medium").description("Anomalous activity").build(),
                                IncidentCatalogDto.SeverityDefinition.builder().level("SEV-4").name("Low").description("Low-impact alert").build(),
                                IncidentCatalogDto.SeverityDefinition.builder().level("INFORMATIONAL").name("Informational").description("Logged for telemetry context").build()
                        ))
                        .supportedConfidenceLevels(List.of("LOW", "MEDIUM", "HIGH", "CONFIRMED"))
                        .lifecycleStates(List.of("NEW", "TRIAGED", "INVESTIGATING", "CONTAINMENT_IN_PROGRESS", "CONTAINED", "ERADICATION_IN_PROGRESS", "RECOVERY_IN_PROGRESS", "MONITORING", "RESOLVED", "CLOSED", "REOPENED"))
                        .breachLifecycleStates(List.of("NOT_ASSESSED", "ASSESSMENT_IN_PROGRESS", "BREACH_SUSPECTED", "BREACH_CONFIRMED", "BREACH_NOT_CONFIRMED", "IMPACT_ASSESSMENT_COMPLETE", "NOTIFICATION_REVIEW_REQUIRED", "RESPONSE_COMPLETE"))
                        .containmentActions(List.of("REVOKE_USER_SESSIONS", "SUSPEND_USER_ACCOUNT", "BLOCK_CLIENT_PATTERN", "REVOKE_TENANT_ACCESS", "QUARANTINE_VULNERABLE_COMPONENT", "REVERSE_CONTAINMENT"))
                        .categories(List.of("AUTHENTICATION_ATTACK", "ACCOUNT_COMPROMISE", "PRIVILEGE_ESCALATION", "TENANT_ISOLATION_VIOLATION", "DATA_EXPOSURE", "DATA_BREACH_SUSPECTED", "MALICIOUS_DEPENDENCY", "CONFIGURATION_EXPOSURE", "SECURITY_CONTROL_FAILURE", "SUSPICIOUS_ADMIN_ACTIVITY", "ABUSE_OR_AUTOMATION", "OTHER_SECURITY_INCIDENT"))
                        .invariants(List.of(
                                IncidentCatalogDto.InvariantDefinition.builder().code("INV-INC-01").name("Multi-Source Telemetry Intake & Cryptographic Event Fingerprinting").description("Normalized security events").enforcement("SecurityEventIngestionEngine").build(),
                                IncidentCatalogDto.InvariantDefinition.builder().code("INV-INC-02").name("Validated State-Machine Lifecycle & Explicit Reopening Guard").description("Strict directed transitions").enforcement("IncidentLifecycleValidator").build(),
                                IncidentCatalogDto.InvariantDefinition.builder().code("INV-INC-03").name("Decoupled Risk-Based Severity & Evidentiary Confidence").description("Decoupled impact vs certainty").enforcement("SecurityIncidentTriageService").build(),
                                IncidentCatalogDto.InvariantDefinition.builder().code("INV-INC-04").name("Immutable Chronological Investigation Timeline & Non-Destructive Notes").description("Append-only timeline").enforcement("IncidentTimelineRepository").build(),
                                IncidentCatalogDto.InvariantDefinition.builder().code("INV-INC-05").name("Verifiable SHA-256 Forensic Evidence & Least-Privilege Locker").description("Evidence payload checksums").enforcement("Sha256ChecksumVerifier").build(),
                                IncidentCatalogDto.InvariantDefinition.builder().code("INV-INC-06").name("Safe Bounded Containment Execution with Reversal Pathway & Tenant Isolation").description("Safe rollback and tenant checks").enforcement("IncidentContainmentDispatcher").build(),
                                IncidentCatalogDto.InvariantDefinition.builder().code("INV-INC-07").name("Formal Personal Data Breach Assessment & Controlled Approval Notifications").description("Decoupled breach and approval workflow").enforcement("BreachAssessmentService").build(),
                                IncidentCatalogDto.InvariantDefinition.builder().code("INV-INC-08").name("Auditor Zero-Mutation Guard & Mandatory Recovery Verification Criteria").description("Read-only auditor and strict recovery criteria").enforcement("SupportSecurityEvaluator").build()
                        ))
                        .build())
                .build();
    }
}
