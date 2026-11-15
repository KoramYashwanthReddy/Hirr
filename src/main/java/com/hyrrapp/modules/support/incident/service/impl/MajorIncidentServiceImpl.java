package com.hyrrapp.modules.support.incident.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.incident.dto.*;
import com.hyrrapp.modules.support.incident.entity.*;
import com.hyrrapp.modules.support.incident.repository.*;
import com.hyrrapp.modules.support.incident.sanitizer.MajorIncidentSecretSanitizer;
import com.hyrrapp.modules.support.incident.service.MajorIncidentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.Year;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

@Service
@RequiredArgsConstructor
@Slf4j
public class MajorIncidentServiceImpl implements MajorIncidentService {

    private final MajorIncidentRepository incidentRepository;
    private final MajorIncidentCaseLinkRepository caseLinkRepository;
    private final MajorIncidentTaskRepository taskRepository;
    private final MajorIncidentTimelineEventRepository timelineEventRepository;
    private final MajorIncidentAssignmentHistoryRepository assignmentHistoryRepository;
    private final MajorIncidentNoteRepository noteRepository;
    private final MajorIncidentRelationshipRepository relationshipRepository;
    private final SupportSecurityEvaluator securityEvaluator;
    private final MajorIncidentSecretSanitizer secretSanitizer;

    private static final AtomicLong INCIDENT_COUNTER = new AtomicLong(System.currentTimeMillis() % 10000);

    @Override
    @Transactional
    public MajorIncidentResponse createMajorIncident(CreateMajorIncidentRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canDeclareMajorIncident()) {
            throw new AccessDeniedException("Access denied: cannot declare major incidents");
        }

        if (request.getSeverityJustification() == null || request.getSeverityJustification().trim().isEmpty()) {
            throw new IllegalArgumentException("Severity justification is required when declaring a major incident.");
        }

        String incidentReference = generateUniqueIncidentReference();
        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Support Personnel";
        String actorEmail = principal != null && principal.getEmail() != null ? principal.getEmail() : null;
        String actorRole = principal != null && principal.getAuthorities() != null && !principal.getAuthorities().isEmpty()
                ? principal.getAuthorities().iterator().next().getAuthority()
                : "ROLE_SUPPORT_SPECIALIST";

        String category = request.getCategory() != null ? request.getCategory().toUpperCase() : "SERVICE_OUTAGE";
        String severity = request.getSeverity() != null ? request.getSeverity().toUpperCase() : "SEV2";
        String priority = request.getPriority() != null ? request.getPriority().toUpperCase() : "P2_HIGH";

        MajorIncidentEntity incident = MajorIncidentEntity.builder()
                .incidentReference(incidentReference)
                .title(request.getTitle())
                .summary(request.getSummary())
                .description(secretSanitizer.sanitize(request.getDescription()))
                .category(category)
                .severity(severity)
                .priority(priority)
                .status("DECLARED")
                .severityJustification(secretSanitizer.sanitize(request.getSeverityJustification()))
                .declaredAt(LocalDateTime.now())
                .declaredById(actorId)
                .declaredByName(actorName)
                .declaredByEmail(actorEmail)
                .declaredByRole(actorRole)
                .originatingCaseId(request.getOriginatingCaseId())
                .originatingCaseReference(request.getOriginatingCaseReference())
                .affectedService(request.getAffectedService())
                .version(0L)
                .build();

        if (request.getIncidentCommanderId() != null && !request.getIncidentCommanderId().isBlank()) {
            incident.setIncidentCommanderId(request.getIncidentCommanderId());
            incident.setIncidentCommanderName(request.getIncidentCommanderName() != null ? request.getIncidentCommanderName() : request.getIncidentCommanderId());
            incident.setIncidentCommanderEmail(request.getIncidentCommanderEmail());
            incident.setIncidentCommanderAssignedAt(LocalDateTime.now());
        }

        MajorIncidentEntity savedIncident = incidentRepository.save(incident);

        // Record initial timeline event
        recordTimelineEvent(
                savedIncident.getId(),
                savedIncident.getIncidentReference(),
                "INCIDENT_DECLARED",
                String.format("Major Incident %s declared with severity %s (%s).", incidentReference, severity, category),
                String.format("{\"severity\":\"%s\",\"category\":\"%s\",\"priority\":\"%s\"}", severity, category, priority),
                actorId,
                actorName,
                actorRole
        );

        // If commander was assigned upon declaration, record in assignment history and timeline
        if (savedIncident.getIncidentCommanderId() != null) {
            MajorIncidentAssignmentHistoryEntity history = MajorIncidentAssignmentHistoryEntity.builder()
                    .incidentId(savedIncident.getId())
                    .previousCommanderId(null)
                    .previousCommanderName(null)
                    .newCommanderId(savedIncident.getIncidentCommanderId())
                    .newCommanderName(savedIncident.getIncidentCommanderName())
                    .assignmentRole("INCIDENT_COMMANDER")
                    .assignmentReason("Initial appointment during incident declaration")
                    .assignedById(actorId)
                    .assignedByName(actorName)
                    .build();
            assignmentHistoryRepository.save(history);

            recordTimelineEvent(
                    savedIncident.getId(),
                    savedIncident.getIncidentReference(),
                    "COMMANDER_ASSIGNED",
                    String.format("%s assigned as Incident Commander.", savedIncident.getIncidentCommanderName()),
                    String.format("{\"commanderId\":\"%s\",\"commanderName\":\"%s\"}", savedIncident.getIncidentCommanderId(), savedIncident.getIncidentCommanderName()),
                    actorId,
                    actorName,
                    actorRole
            );
        }

        // If originating case was linked upon declaration, record in case links table
        if (request.getOriginatingCaseId() != null && !request.getOriginatingCaseId().isBlank()) {
            MajorIncidentCaseLinkEntity caseLink = MajorIncidentCaseLinkEntity.builder()
                    .linkId("LNK-" + Year.now().getValue() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                    .incidentId(savedIncident.getId())
                    .caseId(request.getOriginatingCaseId())
                    .caseReference(request.getOriginatingCaseReference() != null ? request.getOriginatingCaseReference() : request.getOriginatingCaseId())
                    .caseTitle(request.getTitle())
                    .caseType("SUPPORT_TICKET")
                    .casePriority(priority)
                    .associationRationale("Originating support case converted or linked during incident declaration")
                    .isPrimary(true)
                    .associatedById(actorId)
                    .associatedByName(actorName)
                    .build();
            caseLinkRepository.save(caseLink);

            recordTimelineEvent(
                    savedIncident.getId(),
                    savedIncident.getIncidentReference(),
                    "CASE_LINKED",
                    String.format("Originating case %s linked to incident.", caseLink.getCaseReference()),
                    String.format("{\"caseId\":\"%s\",\"caseReference\":\"%s\",\"isPrimary\":true}", caseLink.getCaseId(), caseLink.getCaseReference()),
                    actorId,
                    actorName,
                    actorRole
            );
        }

        return mapToResponse(savedIncident);
    }

    @Override
    @Transactional(readOnly = true)
    public MajorIncidentResponse getMajorIncidentById(Long id, UserPrincipal principal) {
        if (!securityEvaluator.canViewMajorIncidents()) {
            throw new AccessDeniedException("Access denied: cannot view major incidents");
        }
        MajorIncidentEntity incident = incidentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Major incident not found with id: " + id));
        return mapToResponse(incident);
    }

    @Override
    @Transactional(readOnly = true)
    public MajorIncidentResponse getMajorIncidentByReference(String reference, UserPrincipal principal) {
        if (!securityEvaluator.canViewMajorIncidents()) {
            throw new AccessDeniedException("Access denied: cannot view major incidents");
        }
        MajorIncidentEntity incident = incidentRepository.findByIncidentReference(reference)
                .orElseThrow(() -> new ResourceNotFoundException("Major incident not found with reference: " + reference));
        return mapToResponse(incident);
    }

    @Override
    @Transactional(readOnly = true)
    public MajorIncidentDetailResponse getMajorIncidentDetail(Long id, UserPrincipal principal) {
        if (!securityEvaluator.canViewMajorIncidents()) {
            throw new AccessDeniedException("Access denied: cannot view major incidents");
        }
        MajorIncidentEntity incident = incidentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Major incident not found with id: " + id));

        List<MajorIncidentCaseLinkEntity> caseLinks = caseLinkRepository.findByIncidentId(id);
        List<MajorIncidentTimelineEventEntity> events = timelineEventRepository.findByIncidentIdOrderByOccurredAtAsc(id);
        List<MajorIncidentTaskEntity> tasks = taskRepository.findByIncidentIdOrderByCreatedAtDesc(id);
        List<MajorIncidentNoteEntity> notes = noteRepository.findByIncidentIdOrderByCreatedAtDesc(id);
        List<MajorIncidentRelationshipEntity> relationships = relationshipRepository.findBySourceIncidentId(id);
        List<MajorIncidentAssignmentHistoryEntity> assignments = assignmentHistoryRepository.findByIncidentIdOrderByAssignedAtDesc(id);

        return MajorIncidentDetailResponse.builder()
                .id(incident.getId())
                .incidentReference(incident.getIncidentReference())
                .title(incident.getTitle())
                .summary(incident.getSummary())
                .description(incident.getDescription())
                .category(incident.getCategory())
                .severity(incident.getSeverity())
                .priority(incident.getPriority())
                .status(incident.getStatus())
                .severityJustification(incident.getSeverityJustification())
                .declaredAt(incident.getDeclaredAt())
                .declaredById(incident.getDeclaredById())
                .declaredByName(incident.getDeclaredByName())
                .declaredByEmail(incident.getDeclaredByEmail())
                .declaredByRole(incident.getDeclaredByRole())
                .incidentCommanderId(incident.getIncidentCommanderId())
                .incidentCommanderName(incident.getIncidentCommanderName())
                .incidentCommanderEmail(incident.getIncidentCommanderEmail())
                .incidentCommanderAssignedAt(incident.getIncidentCommanderAssignedAt())
                .originatingCaseId(incident.getOriginatingCaseId())
                .originatingCaseReference(incident.getOriginatingCaseReference())
                .affectedService(incident.getAffectedService())
                .resolutionSummary(incident.getResolutionSummary())
                .resolutionType(incident.getResolutionType())
                .resolvedById(incident.getResolvedById())
                .resolvedByName(incident.getResolvedByName())
                .resolvedAt(incident.getResolvedAt())
                .closureNotes(incident.getClosureNotes())
                .closedById(incident.getClosedById())
                .closedByName(incident.getClosedByName())
                .closedAt(incident.getClosedAt())
                .cancellationReason(incident.getCancellationReason())
                .cancelledById(incident.getCancelledById())
                .cancelledByName(incident.getCancelledByName())
                .cancelledAt(incident.getCancelledAt())
                .version(incident.getVersion())
                .createdAt(incident.getCreatedAt())
                .updatedAt(incident.getUpdatedAt())
                .linkedCases(caseLinks.stream().map(this::mapToCaseLinkResponse).toList())
                .recentTimeline(events.stream().map(this::mapToTimelineResponse).toList())
                .activeTasks(tasks.stream().map(this::mapToTaskResponse).toList())
                .recentNotes(notes.stream().map(this::mapToNoteResponse).toList())
                .relationships(relationships.stream().map(this::mapToRelationshipResponse).toList())
                .assignmentHistory(assignments.stream().map(this::mapToAssignmentResponse).toList())
                .build();
    }

    @Override
    @Transactional
    public MajorIncidentResponse updateMajorIncident(Long id, UpdateMajorIncidentRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canUpdateMajorIncident(id)) {
            throw new AccessDeniedException("Access denied: cannot update major incident");
        }

        MajorIncidentEntity incident = incidentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Major incident not found with id: " + id));

        // Optimistic concurrency verification
        if (request.getExpectedVersion() != null && !request.getExpectedVersion().equals(incident.getVersion())) {
            throw new IllegalStateException("Concurrency conflict: The incident was modified by another user (expected version: "
                    + request.getExpectedVersion() + ", actual version: " + incident.getVersion() + "). Please reload and reapply.");
        }

        if (request.getTitle() != null && !request.getTitle().isBlank()) {
            incident.setTitle(request.getTitle());
        }
        if (request.getSummary() != null) {
            incident.setSummary(request.getSummary());
        }
        if (request.getDescription() != null && !request.getDescription().isBlank()) {
            incident.setDescription(secretSanitizer.sanitize(request.getDescription()));
        }
        if (request.getCategory() != null && !request.getCategory().isBlank()) {
            incident.setCategory(request.getCategory().toUpperCase());
        }
        if (request.getPriority() != null && !request.getPriority().isBlank()) {
            incident.setPriority(request.getPriority().toUpperCase());
        }
        if (request.getAffectedService() != null) {
            incident.setAffectedService(request.getAffectedService());
        }

        incident.setUpdatedAt(LocalDateTime.now());
        MajorIncidentEntity saved = incidentRepository.save(incident);
        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MajorIncidentResponse> searchIncidents(
            String keyword,
            String severity,
            String status,
            String category,
            String commanderId,
            Pageable pageable,
            UserPrincipal principal
    ) {
        if (!securityEvaluator.canViewMajorIncidents()) {
            throw new AccessDeniedException("Access denied: cannot view major incidents");
        }

        String filterKeyword = (keyword != null && !keyword.isBlank()) ? keyword.trim() : null;
        String filterSeverity = (severity != null && !severity.isBlank() && !"ALL".equalsIgnoreCase(severity)) ? severity.toUpperCase() : null;
        String filterStatus = (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) ? status.toUpperCase() : null;
        String filterCategory = (category != null && !category.isBlank() && !"ALL".equalsIgnoreCase(category)) ? category.toUpperCase() : null;
        String filterCommander = (commanderId != null && !commanderId.isBlank() && !"ALL".equalsIgnoreCase(commanderId)) ? commanderId.trim() : null;

        Page<MajorIncidentEntity> page = incidentRepository.searchIncidents(filterKeyword, filterSeverity, filterStatus, filterCategory, filterCommander, pageable);
        return page.map(this::mapToResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public MajorIncidentDashboardOverviewDto getDashboardOverview(UserPrincipal principal) {
        if (!securityEvaluator.canViewMajorIncidents()) {
            throw new AccessDeniedException("Access denied: cannot view major incident dashboard metrics");
        }

        List<String> activeStatuses = List.of("DECLARED", "TRIAGED", "ACTIVE", "MONITORING");

        long totalCount = incidentRepository.count();
        long activeCount = incidentRepository.countByStatusIn(activeStatuses);
        long sev1Count = incidentRepository.countBySeverityAndStatusIn("SEV1", activeStatuses);
        long sev2Count = incidentRepository.countBySeverityAndStatusIn("SEV2", activeStatuses);
        long inTriageCount = incidentRepository.countByStatus("TRIAGED");
        long unassignedCommander = incidentRepository.countByStatusInAndIncidentCommanderIdIsNull(activeStatuses);
        long monitoringCount = incidentRepository.countByStatus("MONITORING");
        long resolved24h = incidentRepository.countByStatusAndResolvedAtAfter("RESOLVED", LocalDateTime.now().minusHours(24));

        Map<String, Long> countsBySeverity = new HashMap<>();
        countsBySeverity.put("SEV1", incidentRepository.countBySeverity("SEV1"));
        countsBySeverity.put("SEV2", incidentRepository.countBySeverity("SEV2"));
        countsBySeverity.put("SEV3", incidentRepository.countBySeverity("SEV3"));
        countsBySeverity.put("SEV4", incidentRepository.countBySeverity("SEV4"));

        Map<String, Long> countsByStatus = new HashMap<>();
        for (String st : List.of("DECLARED", "TRIAGED", "ACTIVE", "MONITORING", "RESOLVED", "CLOSED", "CANCELLED")) {
            countsByStatus.put(st, incidentRepository.countByStatus(st));
        }

        List<MajorIncidentEntity> topRecent = incidentRepository.findTop10ByOrderByDeclaredAtDesc();

        return MajorIncidentDashboardOverviewDto.builder()
                .totalIncidentsCount(totalCount)
                .activeIncidentsCount(activeCount)
                .criticalSev1Count(sev1Count)
                .highSev2Count(sev2Count)
                .inTriageCount(inTriageCount)
                .unassignedCommanderCount(unassignedCommander)
                .monitoringCount(monitoringCount)
                .resolvedLast24HoursCount(resolved24h)
                .countsBySeverity(countsBySeverity)
                .countsByStatus(countsByStatus)
                .countsByCategory(Collections.emptyMap())
                .recentIncidents(topRecent.stream().map(this::mapToResponse).toList())
                .build();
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

    private String generateUniqueIncidentReference() {
        int year = Year.now().getValue();
        for (int i = 0; i < 20; i++) {
            long seq = Math.abs(INCIDENT_COUNTER.incrementAndGet() % 9000) + 1000;
            String candidate = String.format("INC-%d-%04d", year, seq);
            if (!incidentRepository.existsByIncidentReference(candidate)) {
                return candidate;
            }
        }
        return "INC-" + year + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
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

    private MajorIncidentCaseLinkResponse mapToCaseLinkResponse(MajorIncidentCaseLinkEntity link) {
        return MajorIncidentCaseLinkResponse.builder()
                .id(link.getId())
                .linkId(link.getLinkId())
                .incidentId(link.getIncidentId())
                .caseId(link.getCaseId())
                .caseReference(link.getCaseReference())
                .caseTitle(link.getCaseTitle())
                .caseType(link.getCaseType())
                .caseStatus(link.getCaseStatus())
                .casePriority(link.getCasePriority())
                .associationRationale(link.getAssociationRationale())
                .isPrimary(link.getIsPrimary())
                .associatedById(link.getAssociatedById())
                .associatedByName(link.getAssociatedByName())
                .associatedAt(link.getAssociatedAt())
                .build();
    }

    private MajorIncidentTimelineEventResponse mapToTimelineResponse(MajorIncidentTimelineEventEntity event) {
        return MajorIncidentTimelineEventResponse.builder()
                .id(event.getId())
                .incidentId(event.getIncidentId())
                .incidentReference(event.getIncidentReference())
                .eventType(event.getEventType())
                .eventSummary(event.getEventSummary())
                .structuredPayload(event.getStructuredPayload())
                .actorId(event.getActorId())
                .actorName(event.getActorName())
                .actorRole(event.getActorRole())
                .occurredAt(event.getOccurredAt())
                .build();
    }

    private MajorIncidentTaskResponse mapToTaskResponse(MajorIncidentTaskEntity task) {
        return MajorIncidentTaskResponse.builder()
                .id(task.getId())
                .taskReference(task.getTaskReference())
                .incidentId(task.getIncidentId())
                .title(task.getTitle())
                .description(task.getDescription())
                .status(task.getStatus())
                .priority(task.getPriority())
                .assignedToId(task.getAssignedToId())
                .assignedToName(task.getAssignedToName())
                .assignedTeam(task.getAssignedTeam())
                .dueAt(task.getDueAt())
                .completionNotes(task.getCompletionNotes())
                .createdById(task.getCreatedById())
                .createdByName(task.getCreatedByName())
                .completedById(task.getCompletedById())
                .completedByName(task.getCompletedByName())
                .createdAt(task.getCreatedAt())
                .completedAt(task.getCompletedAt())
                .updatedAt(task.getUpdatedAt())
                .build();
    }

    private MajorIncidentNoteResponse mapToNoteResponse(MajorIncidentNoteEntity note) {
        return MajorIncidentNoteResponse.builder()
                .id(note.getId())
                .incidentId(note.getIncidentId())
                .noteCategory(note.getNoteCategory())
                .content(note.getContent())
                .authorId(note.getAuthorId())
                .authorName(note.getAuthorName())
                .authorRole(note.getAuthorRole())
                .createdAt(note.getCreatedAt())
                .build();
    }

    private MajorIncidentRelationshipResponse mapToRelationshipResponse(MajorIncidentRelationshipEntity rel) {
        return MajorIncidentRelationshipResponse.builder()
                .id(rel.getId())
                .relationshipId(rel.getRelationshipId())
                .sourceIncidentId(rel.getSourceIncidentId())
                .targetIncidentId(rel.getTargetIncidentId())
                .relationshipType(rel.getRelationshipType())
                .rationale(rel.getRationale())
                .createdById(rel.getCreatedById())
                .createdByName(rel.getCreatedByName())
                .createdAt(rel.getCreatedAt())
                .build();
    }

    private MajorIncidentAssignmentHistoryResponse mapToAssignmentResponse(MajorIncidentAssignmentHistoryEntity assign) {
        return MajorIncidentAssignmentHistoryResponse.builder()
                .id(assign.getId())
                .incidentId(assign.getIncidentId())
                .previousCommanderId(assign.getPreviousCommanderId())
                .previousCommanderName(assign.getPreviousCommanderName())
                .newCommanderId(assign.getNewCommanderId())
                .newCommanderName(assign.getNewCommanderName())
                .assignmentRole(assign.getAssignmentRole())
                .assignmentReason(assign.getAssignmentReason())
                .assignedById(assign.getAssignedById())
                .assignedByName(assign.getAssignedByName())
                .assignedAt(assign.getAssignedAt())
                .build();
    }
}
