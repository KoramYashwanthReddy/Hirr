package com.hyrrapp.modules.support.incident.escalation.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.incident.entity.MajorIncidentEntity;
import com.hyrrapp.modules.support.incident.escalation.dto.*;
import com.hyrrapp.modules.support.incident.escalation.entity.*;
import com.hyrrapp.modules.support.incident.escalation.repository.*;
import com.hyrrapp.modules.support.incident.escalation.service.EscalationManagementService;
import com.hyrrapp.modules.support.incident.repository.MajorIncidentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.Year;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class EscalationManagementServiceImpl implements EscalationManagementService {

    private final SupportEscalationRepository escalationRepository;
    private final ExecutiveComplaintRepository complaintRepository;
    private final EscalationOwnershipHistoryRepository ownershipHistoryRepository;
    private final EscalationManagerialDecisionRepository decisionRepository;
    private final EscalationInternalNoteRepository noteRepository;
    private final EscalationTimelineEventRepository timelineEventRepository;
    private final EscalationDeadlineRepository deadlineRepository;
    private final MajorIncidentRepository majorIncidentRepository;
    private final SupportSecurityEvaluator securityEvaluator;

    @Override
    @Transactional
    public SupportEscalationResponse createEscalation(CreateEscalationRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canCreateEscalation(principal)) {
            throw new AccessDeniedException("User is not authorized to create an escalation");
        }

        if ("OTHER".equalsIgnoreCase(req.getCategory()) && (req.getCategoryDetails() == null || req.getCategoryDetails().isBlank())) {
            throw new IllegalArgumentException("Category details are required when category is OTHER");
        }

        // Validate non-duplicative active escalation rule
        List<SupportEscalationEntity> activeExisting = escalationRepository.findActiveByCaseIdAndCategory(req.getCaseId(), req.getCategory());
        if (!activeExisting.isEmpty()) {
            throw new IllegalStateException("An active escalation already exists for Case " + req.getCaseReference() + " in category " + req.getCategory());
        }

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorEmail = principal != null ? principal.getUsername() : "";
        String actorRole = getActorRole(principal);

        String ref = generateEscalationReference();
        String priority = req.getPriority() != null ? req.getPriority() : "P2_HIGH";

        // Deadline computation defaults if not explicitly provided
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime targetAck = req.getTargetAcknowledgementAt() != null ? req.getTargetAcknowledgementAt() : calculateDefaultAckDeadline(now, priority);
        LocalDateTime targetResp = req.getTargetResponseAt() != null ? req.getTargetResponseAt() : calculateDefaultResponseDeadline(now, priority);
        LocalDateTime targetRes = req.getTargetResolutionAt() != null ? req.getTargetResolutionAt() : calculateDefaultResolutionDeadline(now, priority);

        SupportEscalationEntity entity = SupportEscalationEntity.builder()
                .escalationReference(ref)
                .caseId(req.getCaseId())
                .caseReference(req.getCaseReference())
                .caseTitle(req.getCaseTitle())
                .incidentId(req.getIncidentId())
                .incidentReference(req.getIncidentReference())
                .companyId(req.getCompanyId())
                .companyName(req.getCompanyName())
                .category(req.getCategory())
                .categoryDetails(req.getCategoryDetails())
                .reason(req.getReason())
                .priority(priority)
                .status("SUBMITTED")
                .requestingUserId(actorId)
                .requestingUserName(actorName)
                .requestingUserEmail(actorEmail)
                .assignedManagerId(req.getAssignedManagerId())
                .assignedManagerName(req.getAssignedManagerName())
                .acknowledgementStatus("UNASSIGNED")
                .targetAcknowledgementAt(targetAck)
                .targetResponseAt(targetResp)
                .targetResolutionAt(targetRes)
                .isDeadlineBreached(false)
                .breachedDeadlineType("NONE")
                .slaPaused(false)
                .version(0L)
                .build();

        SupportEscalationEntity saved = escalationRepository.save(entity);

        // Record initial deadlines
        recordDeadline(saved.getId(), "ACKNOWLEDGEMENT", targetAck);
        recordDeadline(saved.getId(), "FIRST_RESPONSE", targetResp);
        recordDeadline(saved.getId(), "FINAL_RESOLUTION", targetRes);

        // Record timeline event
        recordTimelineEvent(saved.getId(), "ESCALATION_CREATED", null, "SUBMITTED",
                "Escalation created for Case " + saved.getCaseReference() + " by " + actorName,
                actorId, actorName, actorRole);

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public SupportEscalationResponse getEscalationById(Long id, UserPrincipal principal) {
        if (!securityEvaluator.canViewEscalations(principal)) {
            throw new AccessDeniedException("User is not authorized to view escalations");
        }
        SupportEscalationEntity entity = findEscalationOrThrow(id);
        return mapToResponse(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public SupportEscalationResponse getEscalationByReference(String reference, UserPrincipal principal) {
        if (!securityEvaluator.canViewEscalations(principal)) {
            throw new AccessDeniedException("User is not authorized to view escalations");
        }
        SupportEscalationEntity entity = escalationRepository.findByEscalationReference(reference)
                .orElseThrow(() -> new NoSuchElementException("Escalation not found with reference " + reference));
        return mapToResponse(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SupportEscalationResponse> searchEscalations(
            String status, String priority, String category, String ownerId,
            Boolean isBreached, Boolean incidentLinked, String query,
            Pageable pageable, UserPrincipal principal) {
        if (!securityEvaluator.canViewEscalations(principal)) {
            throw new AccessDeniedException("User is not authorized to view escalations");
        }

        Page<SupportEscalationEntity> page = escalationRepository.searchEscalations(
                status, priority, category, ownerId, isBreached, incidentLinked, query, pageable);

        return page.map(this::mapToResponse);
    }

    @Override
    @Transactional
    public SupportEscalationResponse updateEscalation(Long id, UpdateEscalationRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canUpdateEscalation(principal)) {
            throw new AccessDeniedException("User is not authorized to update escalations");
        }

        SupportEscalationEntity entity = findEscalationOrThrow(id);
        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        if (req.getCategory() != null) entity.setCategory(req.getCategory());
        if (req.getCategoryDetails() != null) entity.setCategoryDetails(req.getCategoryDetails());
        if (req.getReason() != null) entity.setReason(req.getReason());
        if (req.getIncidentId() != null) {
            entity.setIncidentId(req.getIncidentId());
            entity.setIncidentReference(req.getIncidentReference());
        }
        if (req.getAssignedManagerId() != null) {
            entity.setAssignedManagerId(req.getAssignedManagerId());
            entity.setAssignedManagerName(req.getAssignedManagerName());
        }
        if (req.getTargetAcknowledgementAt() != null) entity.setTargetAcknowledgementAt(req.getTargetAcknowledgementAt());
        if (req.getTargetResponseAt() != null) entity.setTargetResponseAt(req.getTargetResponseAt());
        if (req.getTargetResolutionAt() != null) entity.setTargetResolutionAt(req.getTargetResolutionAt());

        SupportEscalationEntity saved = escalationRepository.save(entity);

        recordTimelineEvent(saved.getId(), "ESCALATION_UPDATED", saved.getStatus(), saved.getStatus(),
                "Escalation details updated by " + actorName, actorId, actorName, actorRole);

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public SupportEscalationResponse acceptOrRejectEscalation(Long id, AcceptRejectEscalationRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canUpdateEscalation(principal)) {
            throw new AccessDeniedException("User is not authorized to accept or reject escalations");
        }

        SupportEscalationEntity entity = findEscalationOrThrow(id);
        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        String previousStatus = entity.getStatus();
        if ("ACCEPT".equalsIgnoreCase(req.getAction())) {
            entity.setStatus("ACCEPTED");
            if (req.getInitialOwnerId() != null && !req.getInitialOwnerId().isBlank()) {
                entity.setCurrentOwnerId(req.getInitialOwnerId());
                entity.setCurrentOwnerName(req.getInitialOwnerName());
                entity.setCurrentOwnerEmail(req.getInitialOwnerEmail());
                entity.setAcknowledgementStatus("ASSIGNED");
                entity.setStatus("IN_PROGRESS");

                recordOwnershipHistory(entity.getId(), null, null,
                        req.getInitialOwnerId(), req.getInitialOwnerName(), req.getInitialOwnerEmail(),
                        "INITIAL_ASSIGNMENT", req.getReason(), "Initial assignment upon acceptance", null,
                        actorId, actorName);
            }

            recordTimelineEvent(entity.getId(), "ESCALATION_ACCEPTED", previousStatus, entity.getStatus(),
                    "Escalation accepted: " + req.getReason(), actorId, actorName, actorRole);

        } else if ("REJECT".equalsIgnoreCase(req.getAction())) {
            if (req.getReason() == null || req.getReason().isBlank()) {
                throw new IllegalArgumentException("Rejection reason is required");
            }
            entity.setStatus("REJECTED");
            entity.setRejectionReason(req.getReason());

            recordTimelineEvent(entity.getId(), "ESCALATION_REJECTED", previousStatus, "REJECTED",
                    "Escalation rejected: " + req.getReason(), actorId, actorName, actorRole);
        } else {
            throw new IllegalArgumentException("Invalid action: " + req.getAction() + ". Must be ACCEPT or REJECT");
        }

        SupportEscalationEntity saved = escalationRepository.save(entity);
        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public SupportEscalationResponse assignOwner(Long id, AssignEscalationOwnerRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canTransferEscalation(principal)) {
            throw new AccessDeniedException("User is not authorized to assign escalation owner");
        }

        SupportEscalationEntity entity = findEscalationOrThrow(id);
        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        String previousOwnerId = entity.getCurrentOwnerId();
        String previousOwnerName = entity.getCurrentOwnerName();

        entity.setCurrentOwnerId(req.getOwnerId());
        entity.setCurrentOwnerName(req.getOwnerName());
        entity.setCurrentOwnerEmail(req.getOwnerEmail());
        entity.setAcknowledgementStatus("ASSIGNED");
        if ("SUBMITTED".equals(entity.getStatus()) || "ACCEPTED".equals(entity.getStatus())) {
            entity.setStatus("IN_PROGRESS");
        }

        recordOwnershipHistory(entity.getId(), previousOwnerId, previousOwnerName,
                req.getOwnerId(), req.getOwnerName(), req.getOwnerEmail(),
                previousOwnerId == null ? "INITIAL_ASSIGNMENT" : "REASSIGNMENT",
                req.getReason(), "Assigned by " + actorName, req.getPendingTasks(),
                actorId, actorName);

        recordTimelineEvent(entity.getId(), "OWNERSHIP_ASSIGNED", previousOwnerName, req.getOwnerName(),
                "Ownership assigned to " + req.getOwnerName() + ": " + req.getReason(),
                actorId, actorName, actorRole);

        SupportEscalationEntity saved = escalationRepository.save(entity);
        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public SupportEscalationResponse acknowledgeEscalation(Long id, AcknowledgeEscalationRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canAcknowledgeEscalation(principal)) {
            throw new AccessDeniedException("User is not authorized to acknowledge escalation");
        }

        SupportEscalationEntity entity = findEscalationOrThrow(id);
        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        entity.setAcknowledgementStatus("ACKNOWLEDGED");
        entity.setAcknowledgedAt(LocalDateTime.now());

        // Update ownership history acknowledgement flag
        List<EscalationOwnershipHistoryEntity> history = ownershipHistoryRepository.findByEscalationIdOrderByAssignedAtDesc(entity.getId());
        if (!history.isEmpty()) {
            EscalationOwnershipHistoryEntity latest = history.get(0);
            latest.setIsAcknowledged(true);
            latest.setAcknowledgedAt(LocalDateTime.now());
            ownershipHistoryRepository.save(latest);
        }

        // Update deadline status
        deadlineRepository.findByEscalationIdAndDeadlineType(entity.getId(), "ACKNOWLEDGEMENT")
                .ifPresent(d -> {
                    d.setStatus("MET");
                    d.setActualCompletedAt(LocalDateTime.now());
                    deadlineRepository.save(d);
                });

        recordTimelineEvent(entity.getId(), "OWNERSHIP_ACKNOWLEDGED", "ASSIGNED", "ACKNOWLEDGED",
                "Ownership acknowledged by " + actorName + (req != null && req.getAcknowledgementNote() != null ? " (" + req.getAcknowledgementNote() + ")" : ""),
                actorId, actorName, actorRole);

        SupportEscalationEntity saved = escalationRepository.save(entity);
        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public SupportEscalationResponse transferOwner(Long id, TransferEscalationOwnerRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canTransferEscalation(principal)) {
            throw new AccessDeniedException("User is not authorized to transfer escalation ownership");
        }

        SupportEscalationEntity entity = findEscalationOrThrow(id);
        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        String previousOwnerId = entity.getCurrentOwnerId();
        String previousOwnerName = entity.getCurrentOwnerName();

        entity.setCurrentOwnerId(req.getNewOwnerId());
        entity.setCurrentOwnerName(req.getNewOwnerName());
        entity.setCurrentOwnerEmail(req.getNewOwnerEmail());
        entity.setAcknowledgementStatus("ASSIGNED");

        recordOwnershipHistory(entity.getId(), previousOwnerId, previousOwnerName,
                req.getNewOwnerId(), req.getNewOwnerName(), req.getNewOwnerEmail(),
                "FORMAL_HANDOFF", req.getTransferReason(), req.getHandoffSummary(), req.getPendingTasks(),
                actorId, actorName);

        recordTimelineEvent(entity.getId(), "OWNERSHIP_TRANSFERRED", previousOwnerName, req.getNewOwnerName(),
                "Ownership transferred to " + req.getNewOwnerName() + ". Reason: " + req.getTransferReason(),
                actorId, actorName, actorRole);

        SupportEscalationEntity saved = escalationRepository.save(entity);
        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public SupportEscalationResponse updatePriority(Long id, UpdateEscalationPriorityRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canUpdateEscalation(principal)) {
            throw new AccessDeniedException("User is not authorized to update escalation priority");
        }

        SupportEscalationEntity entity = findEscalationOrThrow(id);
        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        String previousPriority = entity.getPriority();
        entity.setPriority(req.getPriority());

        recordTimelineEvent(entity.getId(), "PRIORITY_CHANGED", previousPriority, req.getPriority(),
                "Priority changed from " + previousPriority + " to " + req.getPriority() + ". Justification: " + req.getJustification(),
                actorId, actorName, actorRole);

        SupportEscalationEntity saved = escalationRepository.save(entity);
        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public SupportEscalationResponse pauseOrResumeSla(Long id, PauseSlaRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canUpdateEscalation(principal)) {
            throw new AccessDeniedException("User is not authorized to pause or resume SLA");
        }

        SupportEscalationEntity entity = findEscalationOrThrow(id);
        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        entity.setSlaPaused(req.isPaused());
        entity.setSlaPauseReason(req.getReason());

        recordTimelineEvent(entity.getId(), req.isPaused() ? "SLA_PAUSED" : "SLA_RESUMED",
                null, null, (req.isPaused() ? "SLA paused: " : "SLA resumed: ") + req.getReason(),
                actorId, actorName, actorRole);

        SupportEscalationEntity saved = escalationRepository.save(entity);
        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public SupportEscalationResponse resolveEscalation(Long id, ResolveEscalationRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canUpdateEscalation(principal)) {
            throw new AccessDeniedException("User is not authorized to resolve escalations");
        }

        SupportEscalationEntity entity = findEscalationOrThrow(id);
        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        String previousStatus = entity.getStatus();
        entity.setStatus("RESOLVED");
        entity.setResolutionSummary(req.getResolutionSummary());
        entity.setResolvedAt(LocalDateTime.now());
        entity.setResolvedById(actorId);
        entity.setResolvedByName(actorName);
        entity.setAcknowledgementStatus("COMPLETED");

        deadlineRepository.findByEscalationIdAndDeadlineType(entity.getId(), "FINAL_RESOLUTION")
                .ifPresent(d -> {
                    d.setStatus("MET");
                    d.setActualCompletedAt(LocalDateTime.now());
                    deadlineRepository.save(d);
                });

        recordTimelineEvent(entity.getId(), "ESCALATION_RESOLVED", previousStatus, "RESOLVED",
                "Escalation resolved by " + actorName + ": " + req.getResolutionSummary(),
                actorId, actorName, actorRole);

        SupportEscalationEntity saved = escalationRepository.save(entity);
        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public SupportEscalationResponse closeEscalation(Long id, CloseEscalationRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canUpdateEscalation(principal)) {
            throw new AccessDeniedException("User is not authorized to close escalations");
        }

        SupportEscalationEntity entity = findEscalationOrThrow(id);
        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        String previousStatus = entity.getStatus();
        entity.setStatus("CLOSED");
        entity.setClosureSummary(req.getClosureSummary());
        entity.setClosedAt(LocalDateTime.now());
        entity.setClosedById(actorId);
        entity.setClosedByName(actorName);

        recordTimelineEvent(entity.getId(), "ESCALATION_CLOSED", previousStatus, "CLOSED",
                "Escalation closed by " + actorName + ": " + req.getClosureSummary(),
                actorId, actorName, actorRole);

        SupportEscalationEntity saved = escalationRepository.save(entity);
        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public SupportEscalationResponse reopenEscalation(Long id, ReopenEscalationRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canUpdateEscalation(principal)) {
            throw new AccessDeniedException("User is not authorized to reopen escalations");
        }

        SupportEscalationEntity entity = findEscalationOrThrow(id);
        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        String previousStatus = entity.getStatus();
        entity.setStatus("REOPENED");
        entity.setReopenReason(req.getReopenReason());
        entity.setReopenedAt(LocalDateTime.now());
        entity.setReopenedById(actorId);
        entity.setReopenedByName(actorName);

        recordTimelineEvent(entity.getId(), "ESCALATION_REOPENED", previousStatus, "REOPENED",
                "Escalation reopened by " + actorName + ". Reason: " + req.getReopenReason(),
                actorId, actorName, actorRole);

        SupportEscalationEntity saved = escalationRepository.save(entity);
        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public EscalationNoteResponse addInternalNote(Long escalationId, CreateInternalNoteRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canViewEscalations(principal)) {
            throw new AccessDeniedException("User is not authorized to add escalation notes");
        }

        SupportEscalationEntity escalation = findEscalationOrThrow(escalationId);
        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        EscalationInternalNoteEntity note = EscalationInternalNoteEntity.builder()
                .escalationId(escalation.getId())
                .complaintId(req.getComplaintId())
                .noteType(req.getNoteType() != null ? req.getNoteType() : "INTERNAL_REVIEW")
                .isConfidential(req.isConfidential())
                .content(req.getContent())
                .authorId(actorId)
                .authorName(actorName)
                .authorRole(actorRole)
                .build();

        EscalationInternalNoteEntity saved = noteRepository.save(note);
        return mapNoteToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EscalationNoteResponse> getInternalNotes(Long escalationId, UserPrincipal principal) {
        if (!securityEvaluator.canViewEscalations(principal)) {
            throw new AccessDeniedException("User is not authorized to view escalation notes");
        }

        boolean canSeeConfidential = securityEvaluator.canViewConfidentialComplaintNotes(principal);
        List<EscalationInternalNoteEntity> notes = canSeeConfidential
                ? noteRepository.findByEscalationIdOrderByCreatedAtDesc(escalationId)
                : noteRepository.findByEscalationIdAndIsConfidentialFalseOrderByCreatedAtDesc(escalationId);

        return notes.stream().map(this::mapNoteToResponse).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<EscalationOwnershipHistoryResponse> getOwnershipHistory(Long escalationId, UserPrincipal principal) {
        if (!securityEvaluator.canViewEscalations(principal)) {
            throw new AccessDeniedException("User is not authorized to view ownership history");
        }
        return ownershipHistoryRepository.findByEscalationIdOrderByAssignedAtDesc(escalationId)
                .stream().map(this::mapOwnershipToResponse).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<EscalationTimelineEventResponse> getTimelineEvents(Long escalationId, UserPrincipal principal) {
        if (!securityEvaluator.canViewEscalations(principal)) {
            throw new AccessDeniedException("User is not authorized to view timeline events");
        }
        return timelineEventRepository.findByEscalationIdOrderByCreatedAtDesc(escalationId)
                .stream().map(this::mapTimelineToResponse).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public EscalationDashboardMetricsResponse getDashboardMetrics(UserPrincipal principal) {
        if (!securityEvaluator.canViewEscalations(principal)) {
            throw new AccessDeniedException("User is not authorized to view metrics");
        }

        List<String> openStatuses = List.of("SUBMITTED", "TRIAGED", "ACCEPTED", "IN_PROGRESS", "ON_HOLD", "REOPENED");
        long totalOpen = escalationRepository.countByStatusIn(openStatuses);
        long critical = escalationRepository.countByPriority("P1_CRITICAL");
        long unassigned = escalationRepository.countByCurrentOwnerIdIsNull();
        long awaitingAck = escalationRepository.countByAcknowledgementStatus("ASSIGNED");
        long breached = escalationRepository.countByIsDeadlineBreachedTrue();
        long complaintsUnderReview = complaintRepository.countByStatus("UNDER_REVIEW");
        long awaitingDecision = decisionRepository.countByDecisionStatus("ACTIVE");
        long resolved = escalationRepository.countByStatus("RESOLVED");
        long incidentLinked = escalationRepository.countByIncidentIdIsNotNull();

        return EscalationDashboardMetricsResponse.builder()
                .totalOpenEscalations(totalOpen)
                .criticalPriorityEscalations(critical)
                .unassignedEscalations(unassigned)
                .awaitingAcknowledgementEscalations(awaitingAck)
                .breachedDeadlineEscalations(breached)
                .executiveComplaintsUnderReview(complaintsUnderReview)
                .awaitingDecisionEscalations(awaitingDecision)
                .recentlyResolvedEscalations(resolved)
                .majorIncidentLinkedEscalations(incidentLinked)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public EscalationWorkspaceOverviewResponse getWorkspaceOverview(UserPrincipal principal) {
        EscalationDashboardMetricsResponse metrics = getDashboardMetrics(principal);
        Pageable recentLimit = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "createdAt"));
        List<SupportEscalationResponse> recentEscalations = escalationRepository.findAll(recentLimit)
                .map(this::mapToResponse).getContent();

        List<ExecutiveComplaintResponse> pendingComplaints = complaintRepository.searchComplaints(
                "UNDER_REVIEW", null, null, null, recentLimit).map(this::mapComplaintToResponse).getContent();

        List<EscalationDecisionResponse> recentDecisions = decisionRepository.findAll(recentLimit)
                .map(this::mapDecisionToResponse).getContent();

        return EscalationWorkspaceOverviewResponse.builder()
                .metrics(metrics)
                .recentEscalations(recentEscalations)
                .pendingComplaints(pendingComplaints)
                .recentDecisions(recentDecisions)
                .build();
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private SupportEscalationEntity findEscalationOrThrow(Long id) {
        return escalationRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Escalation not found with id " + id));
    }

    private String generateEscalationReference() {
        int year = Year.now().getValue();
        int rand = 1000 + new Random().nextInt(9000);
        return String.format("ESC-%d-%04d", year, rand);
    }

    private LocalDateTime calculateDefaultAckDeadline(LocalDateTime now, String priority) {
        return switch (priority) {
            case "P1_CRITICAL" -> now.plusMinutes(15);
            case "P2_HIGH" -> now.plusMinutes(30);
            case "P3_MEDIUM" -> now.plusHours(2);
            default -> now.plusHours(4);
        };
    }

    private LocalDateTime calculateDefaultResponseDeadline(LocalDateTime now, String priority) {
        return switch (priority) {
            case "P1_CRITICAL" -> now.plusHours(1);
            case "P2_HIGH" -> now.plusHours(2);
            case "P3_MEDIUM" -> now.plusHours(4);
            default -> now.plusHours(8);
        };
    }

    private LocalDateTime calculateDefaultResolutionDeadline(LocalDateTime now, String priority) {
        return switch (priority) {
            case "P1_CRITICAL" -> now.plusHours(4);
            case "P2_HIGH" -> now.plusHours(8);
            case "P3_MEDIUM" -> now.plusHours(24);
            default -> now.plusHours(48);
        };
    }

    private void recordDeadline(Long escalationId, String type, LocalDateTime target) {
        EscalationDeadlineEntity deadline = EscalationDeadlineEntity.builder()
                .escalationId(escalationId)
                .deadlineType(type)
                .targetDeadlineAt(target)
                .status("PENDING")
                .breachMinutes(0L)
                .lastEvaluatedAt(LocalDateTime.now())
                .build();
        deadlineRepository.save(deadline);
    }

    private void recordTimelineEvent(Long escalationId, String eventType, String prev, String next, String summary,
                                     String actorId, String actorName, String actorRole) {
        EscalationTimelineEventEntity event = EscalationTimelineEventEntity.builder()
                .escalationId(escalationId)
                .eventType(eventType)
                .previousState(prev)
                .newState(next)
                .summary(summary)
                .actorId(actorId)
                .actorName(actorName)
                .actorRole(actorRole)
                .build();
        timelineEventRepository.save(event);
    }

    private void recordOwnershipHistory(Long escalationId, String prevId, String prevName,
                                        String newId, String newName, String newEmail,
                                        String handoffType, String reason, String summary, String pendingTasks,
                                        String reqId, String reqName) {
        EscalationOwnershipHistoryEntity history = EscalationOwnershipHistoryEntity.builder()
                .escalationId(escalationId)
                .previousOwnerId(prevId)
                .previousOwnerName(prevName)
                .newOwnerId(newId)
                .newOwnerName(newName)
                .newOwnerEmail(newEmail)
                .handoffType(handoffType)
                .handoffReason(reason)
                .handoffSummary(summary)
                .pendingTasks(pendingTasks)
                .requesterId(reqId)
                .requesterName(reqName)
                .isAcknowledged(false)
                .build();
        ownershipHistoryRepository.save(history);
    }

    private SupportEscalationResponse mapToResponse(SupportEscalationEntity e) {
        String incStatus = null;
        String incSev = null;
        if (e.getIncidentId() != null) {
            Optional<MajorIncidentEntity> incOpt = majorIncidentRepository.findById(e.getIncidentId());
            if (incOpt.isPresent()) {
                incStatus = incOpt.get().getStatus();
                incSev = incOpt.get().getSeverity();
            }
        }

        List<EscalationOwnershipHistoryResponse> owners = ownershipHistoryRepository.findByEscalationIdOrderByAssignedAtDesc(e.getId())
                .stream().map(this::mapOwnershipToResponse).collect(Collectors.toList());

        List<EscalationDeadlineResponse> deadlines = deadlineRepository.findByEscalationIdOrderByTargetDeadlineAtAsc(e.getId())
                .stream().map(this::mapDeadlineToResponse).collect(Collectors.toList());

        return SupportEscalationResponse.builder()
                .id(e.getId())
                .escalationReference(e.getEscalationReference())
                .caseId(e.getCaseId())
                .caseReference(e.getCaseReference())
                .caseTitle(e.getCaseTitle())
                .incidentId(e.getIncidentId())
                .incidentReference(e.getIncidentReference())
                .incidentStatus(incStatus)
                .incidentSeverity(incSev)
                .companyId(e.getCompanyId())
                .companyName(e.getCompanyName())
                .category(e.getCategory())
                .categoryDetails(e.getCategoryDetails())
                .reason(e.getReason())
                .priority(e.getPriority())
                .status(e.getStatus())
                .requestingUserId(e.getRequestingUserId())
                .requestingUserName(e.getRequestingUserName())
                .requestingUserEmail(e.getRequestingUserEmail())
                .currentOwnerId(e.getCurrentOwnerId())
                .currentOwnerName(e.getCurrentOwnerName())
                .currentOwnerEmail(e.getCurrentOwnerEmail())
                .assignedManagerId(e.getAssignedManagerId())
                .assignedManagerName(e.getAssignedManagerName())
                .acknowledgementStatus(e.getAcknowledgementStatus())
                .acknowledgedAt(e.getAcknowledgedAt())
                .targetAcknowledgementAt(e.getTargetAcknowledgementAt())
                .targetResponseAt(e.getTargetResponseAt())
                .targetResolutionAt(e.getTargetResolutionAt())
                .isDeadlineBreached(e.getIsDeadlineBreached())
                .breachedDeadlineType(e.getBreachedDeadlineType())
                .slaPaused(e.getSlaPaused())
                .slaPauseReason(e.getSlaPauseReason())
                .rejectionReason(e.getRejectionReason())
                .cancellationReason(e.getCancellationReason())
                .resolutionSummary(e.getResolutionSummary())
                .resolvedAt(e.getResolvedAt())
                .resolvedById(e.getResolvedById())
                .resolvedByName(e.getResolvedByName())
                .closureSummary(e.getClosureSummary())
                .closedAt(e.getClosedAt())
                .closedById(e.getClosedById())
                .closedByName(e.getClosedByName())
                .reopenReason(e.getReopenReason())
                .reopenedAt(e.getReopenedAt())
                .reopenedById(e.getReopenedById())
                .reopenedByName(e.getReopenedByName())
                .version(e.getVersion())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .ownershipHistory(owners)
                .deadlines(deadlines)
                .build();
    }

    private EscalationOwnershipHistoryResponse mapOwnershipToResponse(EscalationOwnershipHistoryEntity h) {
        return EscalationOwnershipHistoryResponse.builder()
                .id(h.getId())
                .escalationId(h.getEscalationId())
                .previousOwnerId(h.getPreviousOwnerId())
                .previousOwnerName(h.getPreviousOwnerName())
                .newOwnerId(h.getNewOwnerId())
                .newOwnerName(h.getNewOwnerName())
                .newOwnerEmail(h.getNewOwnerEmail())
                .handoffType(h.getHandoffType())
                .handoffReason(h.getHandoffReason())
                .handoffSummary(h.getHandoffSummary())
                .pendingTasks(h.getPendingTasks())
                .requesterId(h.getRequesterId())
                .requesterName(h.getRequesterName())
                .assignedAt(h.getAssignedAt())
                .acknowledgedAt(h.getAcknowledgedAt())
                .isAcknowledged(h.getIsAcknowledged())
                .build();
    }

    private EscalationDeadlineResponse mapDeadlineToResponse(EscalationDeadlineEntity d) {
        return EscalationDeadlineResponse.builder()
                .id(d.getId())
                .escalationId(d.getEscalationId())
                .deadlineType(d.getDeadlineType())
                .targetDeadlineAt(d.getTargetDeadlineAt())
                .actualCompletedAt(d.getActualCompletedAt())
                .status(d.getStatus())
                .breachMinutes(d.getBreachMinutes())
                .statusChangeReason(d.getStatusChangeReason())
                .lastEvaluatedAt(d.getLastEvaluatedAt())
                .createdAt(d.getCreatedAt())
                .build();
    }

    private EscalationNoteResponse mapNoteToResponse(EscalationInternalNoteEntity n) {
        return EscalationNoteResponse.builder()
                .id(n.getId())
                .escalationId(n.getEscalationId())
                .complaintId(n.getComplaintId())
                .noteType(n.getNoteType())
                .isConfidential(n.getIsConfidential())
                .content(n.getContent())
                .authorId(n.getAuthorId())
                .authorName(n.getAuthorName())
                .authorRole(n.getAuthorRole())
                .createdAt(n.getCreatedAt())
                .build();
    }

    private EscalationTimelineEventResponse mapTimelineToResponse(EscalationTimelineEventEntity t) {
        return EscalationTimelineEventResponse.builder()
                .id(t.getId())
                .escalationId(t.getEscalationId())
                .eventType(t.getEventType())
                .previousState(t.getPreviousState())
                .newState(t.getNewState())
                .summary(t.getSummary())
                .actorId(t.getActorId())
                .actorName(t.getActorName())
                .actorRole(t.getActorRole())
                .createdAt(t.getCreatedAt())
                .build();
    }

    private ExecutiveComplaintResponse mapComplaintToResponse(ExecutiveComplaintEntity c) {
        return ExecutiveComplaintResponse.builder()
                .id(c.getId())
                .complaintReference(c.getComplaintReference())
                .caseId(c.getCaseId())
                .caseReference(c.getCaseReference())
                .escalationId(c.getEscalationId())
                .escalationReference(c.getEscalationReference())
                .companyId(c.getCompanyId())
                .companyName(c.getCompanyName())
                .customerContactName(c.getCustomerContactName())
                .customerContactEmail(c.getCustomerContactEmail())
                .customerContactTitle(c.getCustomerContactTitle())
                .category(c.getCategory())
                .categoryDetails(c.getCategoryDetails())
                .intakeSource(c.getIntakeSource())
                .dateReceived(c.getDateReceived())
                .subject(c.getSubject())
                .summary(c.getSummary())
                .detailedDescription(c.getDetailedDescription())
                .requestedOutcome(c.getRequestedOutcome())
                .confidentialityLevel(c.getConfidentialityLevel())
                .status(c.getStatus())
                .assignedManagerId(c.getAssignedManagerId())
                .assignedManagerName(c.getAssignedManagerName())
                .assignedManagerEmail(c.getAssignedManagerEmail())
                .outcomeType(c.getOutcomeType())
                .outcomeSummary(c.getOutcomeSummary())
                .resolutionSummary(c.getResolutionSummary())
                .resolvedAt(c.getResolvedAt())
                .resolvedById(c.getResolvedById())
                .resolvedByName(c.getResolvedByName())
                .version(c.getVersion())
                .createdAt(c.getCreatedAt())
                .updatedAt(c.getUpdatedAt())
                .build();
    }

    private EscalationDecisionResponse mapDecisionToResponse(EscalationManagerialDecisionEntity d) {
        return EscalationDecisionResponse.builder()
                .id(d.getId())
                .decisionReference(d.getDecisionReference())
                .escalationId(d.getEscalationId())
                .complaintId(d.getComplaintId())
                .decisionType(d.getDecisionType())
                .title(d.getTitle())
                .rationale(d.getRationale())
                .followUpRequirements(d.getFollowUpRequirements())
                .evidenceReferences(d.getEvidenceReferences())
                .decisionStatus(d.getDecisionStatus())
                .supersededById(d.getSupersededById())
                .decisionMakerId(d.getDecisionMakerId())
                .decisionMakerName(d.getDecisionMakerName())
                .decisionMakerRole(d.getDecisionMakerRole())
                .createdAt(d.getCreatedAt())
                .build();
    }

    private String getActorId(UserPrincipal principal) {
        return principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
    }

    private String getActorName(UserPrincipal principal) {
        if (principal == null) return "System Escalation Manager";
        String first = principal.getFirstName() != null ? principal.getFirstName() : "";
        String last = principal.getLastName() != null ? principal.getLastName() : "";
        String full = (first + " " + last).trim();
        if (!full.isEmpty()) return full;
        return principal.getUsername() != null ? principal.getUsername() : "System Escalation Manager";
    }

    private String getActorRole(UserPrincipal principal) {
        return principal != null && principal.getAuthorities() != null && !principal.getAuthorities().isEmpty()
                ? principal.getAuthorities().iterator().next().getAuthority()
                : "ROLE_ESCALATION_MANAGER";
    }
}
