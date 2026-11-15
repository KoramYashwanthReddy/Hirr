package com.hyrrapp.modules.support.incident.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.incident.dto.*;
import com.hyrrapp.modules.support.incident.entity.*;
import com.hyrrapp.modules.support.incident.repository.*;
import com.hyrrapp.modules.support.incident.sanitizer.MajorIncidentSecretSanitizer;
import com.hyrrapp.modules.support.incident.service.MajorIncidentCoordinationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.Year;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

@Service
@RequiredArgsConstructor
@Slf4j
public class MajorIncidentCoordinationServiceImpl implements MajorIncidentCoordinationService {

    private final MajorIncidentRepository incidentRepository;
    private final MajorIncidentCaseLinkRepository caseLinkRepository;
    private final MajorIncidentAssignmentHistoryRepository assignmentHistoryRepository;
    private final MajorIncidentTimelineEventRepository timelineEventRepository;
    private final MajorIncidentTaskRepository taskRepository;
    private final MajorIncidentNoteRepository noteRepository;
    private final MajorIncidentRelationshipRepository relationshipRepository;
    private final SupportSecurityEvaluator securityEvaluator;
    private final MajorIncidentSecretSanitizer secretSanitizer;

    private static final AtomicLong TASK_COUNTER = new AtomicLong(System.currentTimeMillis() % 10000);

    @Override
    @Transactional
    public MajorIncidentAssignmentHistoryResponse assignIncidentCommander(Long incidentId, AssignIncidentCommanderRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canAssignIncidentCommander(incidentId)) {
            throw new AccessDeniedException("Access denied: cannot assign incident commander");
        }

        MajorIncidentEntity incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Major incident not found with id: " + incidentId));

        if (request.getExpectedVersion() != null && !request.getExpectedVersion().equals(incident.getVersion())) {
            throw new IllegalStateException("Concurrency conflict: Incident state has been updated. Please refresh and reapply.");
        }

        String previousCommanderId = incident.getIncidentCommanderId();
        String previousCommanderName = incident.getIncidentCommanderName();

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        incident.setIncidentCommanderId(request.getCommanderId());
        incident.setIncidentCommanderName(request.getCommanderName());
        if (request.getCommanderEmail() != null) {
            incident.setIncidentCommanderEmail(request.getCommanderEmail());
        }
        incident.setIncidentCommanderAssignedAt(LocalDateTime.now());
        incident.setUpdatedAt(LocalDateTime.now());
        incidentRepository.save(incident);

        MajorIncidentAssignmentHistoryEntity history = MajorIncidentAssignmentHistoryEntity.builder()
                .incidentId(incidentId)
                .previousCommanderId(previousCommanderId)
                .previousCommanderName(previousCommanderName)
                .newCommanderId(request.getCommanderId())
                .newCommanderName(request.getCommanderName())
                .assignmentRole(request.getRole() != null ? request.getRole() : "INCIDENT_COMMANDER")
                .assignmentReason(request.getAssignmentReason() != null ? secretSanitizer.sanitize(request.getAssignmentReason()) : "Commander assignment")
                .assignedById(actorId)
                .assignedByName(actorName)
                .build();
        MajorIncidentAssignmentHistoryEntity savedHistory = assignmentHistoryRepository.save(history);

        String eventType = previousCommanderId != null ? "COMMANDER_REASSIGNED" : "COMMANDER_ASSIGNED";
        String summary = previousCommanderId != null
                ? String.format("Incident Commander changed from %s to %s. Reason: %s", previousCommanderName, request.getCommanderName(), request.getAssignmentReason())
                : String.format("%s appointed as Incident Commander.", request.getCommanderName());

        recordTimelineEvent(
                incident.getId(),
                incident.getIncidentReference(),
                eventType,
                summary,
                String.format("{\"newCommanderId\":\"%s\",\"newCommanderName\":\"%s\"}", request.getCommanderId(), request.getCommanderName()),
                actorId,
                actorName,
                actorRole
        );

        return mapToAssignmentResponse(savedHistory);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MajorIncidentAssignmentHistoryResponse> getAssignmentHistory(Long incidentId, UserPrincipal principal) {
        if (!securityEvaluator.canViewMajorIncidents()) {
            throw new AccessDeniedException("Access denied: cannot view assignment history");
        }
        return assignmentHistoryRepository.findByIncidentIdOrderByAssignedAtDesc(incidentId).stream()
                .map(this::mapToAssignmentResponse)
                .toList();
    }

    @Override
    @Transactional
    public MajorIncidentCaseLinkResponse linkSupportCase(Long incidentId, LinkSupportCaseRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canLinkSupportCase(incidentId)) {
            throw new AccessDeniedException("Access denied: cannot link support case to incident");
        }

        MajorIncidentEntity incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Major incident not found with id: " + incidentId));

        if (caseLinkRepository.existsByIncidentIdAndCaseId(incidentId, request.getCaseId())) {
            throw new IllegalStateException(String.format("Case %s is already linked to major incident %s", request.getCaseReference(), incident.getIncidentReference()));
        }

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        String linkId = "LNK-" + Year.now().getValue() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        MajorIncidentCaseLinkEntity link = MajorIncidentCaseLinkEntity.builder()
                .linkId(linkId)
                .incidentId(incidentId)
                .caseId(request.getCaseId())
                .caseReference(request.getCaseReference())
                .caseTitle(request.getCaseTitle())
                .caseType(request.getCaseType() != null ? request.getCaseType() : "SUPPORT_TICKET")
                .caseStatus(request.getCaseStatus())
                .casePriority(request.getCasePriority())
                .associationRationale(request.getAssociationRationale() != null ? secretSanitizer.sanitize(request.getAssociationRationale()) : "Linked to major incident")
                .isPrimary(Boolean.TRUE.equals(request.getIsPrimary()))
                .associatedById(actorId)
                .associatedByName(actorName)
                .build();

        MajorIncidentCaseLinkEntity saved = caseLinkRepository.save(link);

        recordTimelineEvent(
                incident.getId(),
                incident.getIncidentReference(),
                "CASE_LINKED",
                String.format("Support case %s linked to incident by %s. Rationale: %s", request.getCaseReference(), actorName, request.getAssociationRationale()),
                String.format("{\"caseId\":\"%s\",\"caseReference\":\"%s\",\"isPrimary\":%b}", request.getCaseId(), request.getCaseReference(), link.getIsPrimary()),
                actorId,
                actorName,
                actorRole
        );

        return mapToCaseLinkResponse(saved);
    }

    @Override
    @Transactional
    public void unlinkSupportCase(Long incidentId, String caseId, UnlinkSupportCaseRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canUnlinkSupportCase(incidentId)) {
            throw new AccessDeniedException("Access denied: cannot unlink support case from incident");
        }

        MajorIncidentEntity incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Major incident not found with id: " + incidentId));

        MajorIncidentCaseLinkEntity link = caseLinkRepository.findByIncidentIdAndCaseId(incidentId, caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Case link not found for case id: " + caseId));

        String caseRef = link.getCaseReference();
        caseLinkRepository.delete(link);

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        recordTimelineEvent(
                incident.getId(),
                incident.getIncidentReference(),
                "CASE_UNLINKED",
                String.format("Support case %s unlinked from incident by %s. Reason: %s", caseRef, actorName, request.getReason()),
                String.format("{\"caseId\":\"%s\",\"caseReference\":\"%s\",\"reason\":\"%s\"}", caseId, caseRef, request.getReason()),
                actorId,
                actorName,
                actorRole
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<MajorIncidentCaseLinkResponse> getLinkedCases(Long incidentId, UserPrincipal principal) {
        if (!securityEvaluator.canViewMajorIncidents()) {
            throw new AccessDeniedException("Access denied: cannot view linked cases");
        }
        return caseLinkRepository.findByIncidentId(incidentId).stream()
                .map(this::mapToCaseLinkResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<MajorIncidentTimelineEventResponse> getTimelineEvents(Long incidentId, UserPrincipal principal) {
        if (!securityEvaluator.canViewMajorIncidents()) {
            throw new AccessDeniedException("Access denied: cannot view incident timeline");
        }
        return timelineEventRepository.findByIncidentIdOrderByOccurredAtAsc(incidentId).stream()
                .map(this::mapToTimelineResponse)
                .toList();
    }

    @Override
    @Transactional
    public MajorIncidentNoteResponse addInternalNote(Long incidentId, AddIncidentNoteRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canAddIncidentNote(incidentId)) {
            throw new AccessDeniedException("Access denied: cannot add internal note to incident");
        }

        MajorIncidentEntity incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Major incident not found with id: " + incidentId));

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        MajorIncidentNoteEntity note = MajorIncidentNoteEntity.builder()
                .incidentId(incidentId)
                .noteCategory(request.getNoteCategory() != null ? request.getNoteCategory().toUpperCase() : "OPERATIONAL_UPDATE")
                .content(secretSanitizer.sanitize(request.getContent()))
                .authorId(actorId)
                .authorName(actorName)
                .authorRole(actorRole)
                .build();

        MajorIncidentNoteEntity saved = noteRepository.save(note);

        recordTimelineEvent(
                incident.getId(),
                incident.getIncidentReference(),
                "INTERNAL_NOTE_ADDED",
                String.format("Internal note added by %s (%s).", actorName, note.getNoteCategory()),
                String.format("{\"noteId\":%d,\"category\":\"%s\"}", saved.getId(), note.getNoteCategory()),
                actorId,
                actorName,
                actorRole
        );

        return mapToNoteResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MajorIncidentNoteResponse> getInternalNotes(Long incidentId, UserPrincipal principal) {
        if (!securityEvaluator.canViewMajorIncidents()) {
            throw new AccessDeniedException("Access denied: cannot view incident notes");
        }
        return noteRepository.findByIncidentIdOrderByCreatedAtDesc(incidentId).stream()
                .map(this::mapToNoteResponse)
                .toList();
    }

    @Override
    @Transactional
    public MajorIncidentTaskResponse createTask(Long incidentId, CreateIncidentTaskRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canManageIncidentTasks(incidentId)) {
            throw new AccessDeniedException("Access denied: cannot create incident tasks");
        }

        MajorIncidentEntity incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Major incident not found with id: " + incidentId));

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        String taskRef = generateUniqueTaskReference();
        MajorIncidentTaskEntity task = MajorIncidentTaskEntity.builder()
                .taskReference(taskRef)
                .incidentId(incidentId)
                .title(request.getTitle())
                .description(request.getDescription() != null ? secretSanitizer.sanitize(request.getDescription()) : null)
                .status("PENDING")
                .priority(request.getPriority() != null ? request.getPriority().toUpperCase() : "MEDIUM")
                .assignedToId(request.getAssignedToId())
                .assignedToName(request.getAssignedToName())
                .assignedTeam(request.getAssignedTeam())
                .dueAt(request.getDueAt())
                .createdById(actorId)
                .createdByName(actorName)
                .build();

        MajorIncidentTaskEntity saved = taskRepository.save(task);

        recordTimelineEvent(
                incident.getId(),
                incident.getIncidentReference(),
                "TASK_CREATED",
                String.format("Operational task %s created: %s (Priority: %s).", taskRef, task.getTitle(), task.getPriority()),
                String.format("{\"taskId\":%d,\"taskRef\":\"%s\",\"assignedTo\":\"%s\"}", saved.getId(), taskRef, task.getAssignedToName()),
                actorId,
                actorName,
                actorRole
        );

        return mapToTaskResponse(saved);
    }

    @Override
    @Transactional
    public MajorIncidentTaskResponse updateTask(Long incidentId, Long taskId, UpdateIncidentTaskRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canManageIncidentTasks(incidentId)) {
            throw new AccessDeniedException("Access denied: cannot update incident task");
        }

        MajorIncidentTaskEntity task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Incident task not found with id: " + taskId));

        if (!task.getIncidentId().equals(incidentId)) {
            throw new IllegalArgumentException("Task does not belong to specified incident");
        }

        if (request.getTitle() != null && !request.getTitle().isBlank()) {
            task.setTitle(request.getTitle());
        }
        if (request.getDescription() != null) {
            task.setDescription(secretSanitizer.sanitize(request.getDescription()));
        }
        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            task.setStatus(request.getStatus().toUpperCase());
        }
        if (request.getPriority() != null && !request.getPriority().isBlank()) {
            task.setPriority(request.getPriority().toUpperCase());
        }
        if (request.getAssignedToId() != null) {
            task.setAssignedToId(request.getAssignedToId());
            task.setAssignedToName(request.getAssignedToName());
        }
        if (request.getAssignedTeam() != null) {
            task.setAssignedTeam(request.getAssignedTeam());
        }
        if (request.getDueAt() != null) {
            task.setDueAt(request.getDueAt());
        }

        task.setUpdatedAt(LocalDateTime.now());
        MajorIncidentTaskEntity saved = taskRepository.save(task);
        return mapToTaskResponse(saved);
    }

    @Override
    @Transactional
    public MajorIncidentTaskResponse completeTask(Long incidentId, Long taskId, CompleteIncidentTaskRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canManageIncidentTasks(incidentId)) {
            throw new AccessDeniedException("Access denied: cannot complete incident task");
        }

        MajorIncidentEntity incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Major incident not found with id: " + incidentId));

        MajorIncidentTaskEntity task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Incident task not found with id: " + taskId));

        if (!task.getIncidentId().equals(incidentId)) {
            throw new IllegalArgumentException("Task does not belong to specified incident");
        }

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        task.setStatus("COMPLETED");
        task.setCompletedById(actorId);
        task.setCompletedByName(actorName);
        task.setCompletedAt(LocalDateTime.now());
        if (request != null && request.getCompletionNotes() != null) {
            task.setCompletionNotes(secretSanitizer.sanitize(request.getCompletionNotes()));
        }
        task.setUpdatedAt(LocalDateTime.now());
        MajorIncidentTaskEntity saved = taskRepository.save(task);

        recordTimelineEvent(
                incident.getId(),
                incident.getIncidentReference(),
                "TASK_COMPLETED",
                String.format("Operational task %s marked COMPLETED by %s.", task.getTaskReference(), actorName),
                String.format("{\"taskId\":%d,\"taskRef\":\"%s\",\"completedBy\":\"%s\"}", saved.getId(), task.getTaskReference(), actorName),
                actorId,
                actorName,
                actorRole
        );

        return mapToTaskResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MajorIncidentTaskResponse> getTasks(Long incidentId, UserPrincipal principal) {
        if (!securityEvaluator.canViewMajorIncidents()) {
            throw new AccessDeniedException("Access denied: cannot view incident tasks");
        }
        return taskRepository.findByIncidentIdOrderByCreatedAtDesc(incidentId).stream()
                .map(this::mapToTaskResponse)
                .toList();
    }

    @Override
    @Transactional
    public MajorIncidentRelationshipResponse linkRelatedIncident(Long sourceIncidentId, LinkRelatedIncidentRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canManageIncidentRelationships(sourceIncidentId)) {
            throw new AccessDeniedException("Access denied: cannot link incident relationships");
        }

        if (sourceIncidentId.equals(request.getTargetIncidentId())) {
            throw new IllegalArgumentException("Self-referencing relationship not allowed: an incident cannot be related to itself");
        }

        MajorIncidentEntity sourceIncident = incidentRepository.findById(sourceIncidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Source incident not found with id: " + sourceIncidentId));

        MajorIncidentEntity targetIncident = incidentRepository.findById(request.getTargetIncidentId())
                .orElseThrow(() -> new ResourceNotFoundException("Target incident not found with id: " + request.getTargetIncidentId()));

        String relType = request.getRelationshipType() != null ? request.getRelationshipType().toUpperCase() : "RELATES_TO";

        if (relationshipRepository.existsBySourceIncidentIdAndTargetIncidentIdAndRelationshipType(sourceIncidentId, request.getTargetIncidentId(), relType)) {
            throw new IllegalStateException("Relationship between these incidents already exists");
        }

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        String relId = "REL-" + Year.now().getValue() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        MajorIncidentRelationshipEntity rel = MajorIncidentRelationshipEntity.builder()
                .relationshipId(relId)
                .sourceIncidentId(sourceIncidentId)
                .targetIncidentId(request.getTargetIncidentId())
                .relationshipType(relType)
                .rationale(request.getRationale() != null ? secretSanitizer.sanitize(request.getRationale()) : null)
                .createdById(actorId)
                .createdByName(actorName)
                .build();

        MajorIncidentRelationshipEntity saved = relationshipRepository.save(rel);

        recordTimelineEvent(
                sourceIncident.getId(),
                sourceIncident.getIncidentReference(),
                "RELATIONSHIP_LINKED",
                String.format("Linked as %s to incident %s by %s.", relType, targetIncident.getIncidentReference(), actorName),
                String.format("{\"targetIncidentId\":%d,\"targetRef\":\"%s\",\"type\":\"%s\"}", targetIncident.getId(), targetIncident.getIncidentReference(), relType),
                actorId,
                actorName,
                actorRole
        );

        return MajorIncidentRelationshipResponse.builder()
                .id(saved.getId())
                .relationshipId(saved.getRelationshipId())
                .sourceIncidentId(saved.getSourceIncidentId())
                .sourceIncidentReference(sourceIncident.getIncidentReference())
                .targetIncidentId(saved.getTargetIncidentId())
                .targetIncidentReference(targetIncident.getIncidentReference())
                .relationshipType(saved.getRelationshipType())
                .rationale(saved.getRationale())
                .createdById(saved.getCreatedById())
                .createdByName(saved.getCreatedByName())
                .createdAt(saved.getCreatedAt())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<MajorIncidentRelationshipResponse> getRelationships(Long incidentId, UserPrincipal principal) {
        if (!securityEvaluator.canViewMajorIncidents()) {
            throw new AccessDeniedException("Access denied: cannot view incident relationships");
        }

        MajorIncidentEntity sourceIncident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Major incident not found with id: " + incidentId));

        return relationshipRepository.findBySourceIncidentId(incidentId).stream()
                .map(rel -> {
                    String targetRef = incidentRepository.findById(rel.getTargetIncidentId())
                            .map(MajorIncidentEntity::getIncidentReference)
                            .orElse("N/A");
                    return MajorIncidentRelationshipResponse.builder()
                            .id(rel.getId())
                            .relationshipId(rel.getRelationshipId())
                            .sourceIncidentId(rel.getSourceIncidentId())
                            .sourceIncidentReference(sourceIncident.getIncidentReference())
                            .targetIncidentId(rel.getTargetIncidentId())
                            .targetIncidentReference(targetRef)
                            .relationshipType(rel.getRelationshipType())
                            .rationale(rel.getRationale())
                            .createdById(rel.getCreatedById())
                            .createdByName(rel.getCreatedByName())
                            .createdAt(rel.getCreatedAt())
                            .build();
                })
                .toList();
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

    private String generateUniqueTaskReference() {
        int year = Year.now().getValue();
        long seq = Math.abs(TASK_COUNTER.incrementAndGet() % 9000) + 1000;
        return String.format("TSK-%d-%04d", year, seq);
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

