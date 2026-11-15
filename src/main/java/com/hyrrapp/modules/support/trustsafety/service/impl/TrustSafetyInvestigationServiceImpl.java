package com.hyrrapp.modules.support.trustsafety.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.trustsafety.dto.*;
import com.hyrrapp.modules.support.trustsafety.entity.*;
import com.hyrrapp.modules.support.trustsafety.repository.*;
import com.hyrrapp.modules.support.trustsafety.sanitizer.TrustSafetySecretSanitizer;
import com.hyrrapp.modules.support.trustsafety.service.TrustSafetyAuditService;
import com.hyrrapp.modules.support.trustsafety.service.TrustSafetyInvestigationService;
import com.hyrrapp.modules.support.trustsafety.service.TrustSafetyNotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.Year;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class TrustSafetyInvestigationServiceImpl implements TrustSafetyInvestigationService {

    private final TrustSafetyInvestigationRepository investigationRepository;
    private final TrustSafetyInvestigationAssignmentRepository assignmentRepository;
    private final TrustSafetyInvestigationNoteRepository noteRepository;
    private final TrustSafetyRelatedEntityRepository relatedEntityRepository;
    private final TrustSafetyEvidenceReferenceRepository evidenceReferenceRepository;
    private final TrustSafetyAuditService auditService;
    private final TrustSafetyNotificationService notificationService;
    private final TrustSafetySecretSanitizer secretSanitizer;
    private final SupportSecurityEvaluator securityEvaluator;

    private static final Map<String, Set<String>> VALID_TRANSITIONS = new HashMap<>();

    static {
        VALID_TRANSITIONS.put("OPEN", Set.of("AWAITING_TRIAGE", "ASSIGNED", "IN_INVESTIGATION", "CLOSED"));
        VALID_TRANSITIONS.put("AWAITING_TRIAGE", Set.of("ASSIGNED", "IN_INVESTIGATION", "CLOSED"));
        VALID_TRANSITIONS.put("ASSIGNED", Set.of("IN_INVESTIGATION", "AWAITING_INTERNAL_REVIEW", "AWAITING_EXTERNAL_INFO", "ESCALATED", "CLOSED"));
        VALID_TRANSITIONS.put("IN_INVESTIGATION", Set.of("AWAITING_INTERNAL_REVIEW", "AWAITING_EXTERNAL_INFO", "ESCALATED", "RESOLVED", "CLOSED"));
        VALID_TRANSITIONS.put("AWAITING_INTERNAL_REVIEW", Set.of("IN_INVESTIGATION", "RESOLVED", "CLOSED", "ESCALATED"));
        VALID_TRANSITIONS.put("AWAITING_EXTERNAL_INFO", Set.of("IN_INVESTIGATION", "RESOLVED", "CLOSED"));
        VALID_TRANSITIONS.put("ESCALATED", Set.of("IN_INVESTIGATION", "AWAITING_INTERNAL_REVIEW", "RESOLVED", "CLOSED"));
        VALID_TRANSITIONS.put("RESOLVED", Set.of("CLOSED", "REOPENED"));
        VALID_TRANSITIONS.put("CLOSED", Set.of("REOPENED"));
        VALID_TRANSITIONS.put("REOPENED", Set.of("IN_INVESTIGATION", "ASSIGNED", "CLOSED"));
    }

    @Override
    @Transactional
    public TrustSafetyInvestigationResponse registerInvestigation(RegisterInvestigationRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canCreateTrustSafetyInvestigation()) {
            throw new AccessDeniedException("Access denied: insufficient permissions or Auditor Zero-Mutation Guard violation");
        }

        String reference = generateInvestigationReference();
        String sanitizedSummary = secretSanitizer.sanitize(request.getInitialSummary());

        String confidentiality = request.getConfidentialityLevel() != null ? request.getConfidentialityLevel() : "CONFIDENTIAL";
        String severity = request.getSeverity() != null ? request.getSeverity() : "MEDIUM";
        String priority = request.getPriority() != null ? request.getPriority() : "MEDIUM";
        String source = request.getReportingSource() != null ? request.getReportingSource() : "INTERNAL_DETECTION";

        LocalDateTime dueDate = request.getDueDate() != null ? request.getDueDate() : LocalDateTime.now().plusDays(calculateDefaultSlaDays(severity));

        String creatorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String creatorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Automated System";

        TrustSafetyInvestigationEntity entity = TrustSafetyInvestigationEntity.builder()
                .investigationReference(reference)
                .title(request.getTitle())
                .category(request.getCategory())
                .initialSummary(sanitizedSummary)
                .status("OPEN")
                .severity(severity)
                .priority(priority)
                .confidentialityLevel(confidentiality)
                .reportingSource(source)
                .assignedInvestigatorId(request.getAssignedInvestigatorId())
                .assignedInvestigatorName(request.getAssignedInvestigatorName())
                .assignedTeamId(request.getAssignedTeamId())
                .assignedTeamName(request.getAssignedTeamName())
                .assignedAt(request.getAssignedInvestigatorId() != null ? LocalDateTime.now() : null)
                .dueDate(dueDate)
                .createdById(creatorId)
                .createdByName(creatorName)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        if (request.getAssignedInvestigatorId() != null) {
            entity.setStatus("ASSIGNED");
        }

        TrustSafetyInvestigationEntity saved = investigationRepository.save(entity);

        // Record audit
        auditService.recordAuditEvent(
                saved.getId(),
                saved.getInvestigationReference(),
                "INVESTIGATION_REGISTERED",
                null,
                saved.getStatus(),
                creatorId,
                creatorName,
                "Registered new Trust and Safety investigation: " + saved.getTitle(),
                String.format("{\"category\":\"%s\",\"severity\":\"%s\",\"priority\":\"%s\"}", saved.getCategory(), saved.getSeverity(), saved.getPriority())
        );

        // Save initial related entities if provided
        if (request.getInitialRelatedEntities() != null && !request.getInitialRelatedEntities().isEmpty()) {
            for (AddRelatedEntityRequest entityReq : request.getInitialRelatedEntities()) {
                addRelatedEntityInternal(saved, entityReq, creatorId);
            }
        }

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public TrustSafetyInvestigationResponse getInvestigationById(Long id, UserPrincipal principal) {
        TrustSafetyInvestigationEntity entity = investigationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Investigation not found with id: " + id));

        enforceObjectLevelAccess(entity, principal);
        return mapToResponse(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public TrustSafetyInvestigationResponse getInvestigationByReference(String reference, UserPrincipal principal) {
        TrustSafetyInvestigationEntity entity = investigationRepository.findByInvestigationReference(reference)
                .orElseThrow(() -> new ResourceNotFoundException("Investigation not found with reference: " + reference));

        enforceObjectLevelAccess(entity, principal);
        return mapToResponse(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TrustSafetyInvestigationResponse> getQueueInvestigations(String queue, Pageable pageable, UserPrincipal principal) {
        if (!securityEvaluator.canViewTrustSafetyDashboard()) {
            throw new AccessDeniedException("Access denied to Trust and Safety queues");
        }

        String principalId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "";
        Page<TrustSafetyInvestigationEntity> page;

        String normalizedQueue = queue != null ? queue.toUpperCase() : "UNASSIGNED";
        switch (normalizedQueue) {
            case "MY_ASSIGNMENTS":
                page = investigationRepository.findMyAssignments(principalId, pageable);
                break;
            case "TEAM_INVESTIGATIONS":
                page = investigationRepository.findTeamInvestigations("ts-triage-team", pageable);
                break;
            case "AWAITING_REVIEW":
                page = investigationRepository.findAwaitingReview(pageable);
                break;
            case "ESCALATED":
                page = investigationRepository.findEscalated(pageable);
                break;
            case "OVERDUE":
                page = investigationRepository.findOverdue(LocalDateTime.now(), pageable);
                break;
            case "REOPENED":
                page = investigationRepository.findReopened(pageable);
                break;
            case "RECENTLY_UPDATED":
                page = investigationRepository.findAll(pageable);
                break;
            case "UNASSIGNED":
            default:
                page = investigationRepository.findUnassigned(pageable);
                break;
        }

        List<TrustSafetyInvestigationResponse> responses = page.getContent().stream()
                .filter(i -> securityEvaluator.canViewTrustSafetyInvestigation(i.getId(), i.getConfidentialityLevel(), i.getAssignedInvestigatorId()))
                .map(this::mapToResponse)
                .collect(Collectors.toList());

        return new PageImpl<>(responses, pageable, page.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TrustSafetyInvestigationResponse> searchInvestigations(
            String status,
            String severity,
            String category,
            String assignedInvestigatorId,
            String query,
            Pageable pageable,
            UserPrincipal principal
    ) {
        if (!securityEvaluator.canViewTrustSafetyDashboard()) {
            throw new AccessDeniedException("Access denied to search Trust and Safety investigations");
        }

        Page<TrustSafetyInvestigationEntity> page = investigationRepository.searchInvestigations(
                status, severity, category, assignedInvestigatorId, query, pageable
        );

        List<TrustSafetyInvestigationResponse> responses = page.getContent().stream()
                .filter(i -> securityEvaluator.canViewTrustSafetyInvestigation(i.getId(), i.getConfidentialityLevel(), i.getAssignedInvestigatorId()))
                .map(this::mapToResponse)
                .collect(Collectors.toList());

        return new PageImpl<>(responses, pageable, page.getTotalElements());
    }

    @Override
    @Transactional
    public TrustSafetyInvestigationResponse assignInvestigator(Long id, AssignInvestigatorRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canAssignTrustSafetyInvestigation()) {
            throw new AccessDeniedException("Access denied: cannot assign Trust and Safety investigator");
        }

        TrustSafetyInvestigationEntity investigation = investigationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Investigation not found with id: " + id));

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Automated System";

        // Conflict of Interest Detection
        boolean conflictDetected = checkConflictOfInterest(investigation, request.getNewInvestigatorId());
        boolean overrideApplied = false;

        if (conflictDetected) {
            investigation.setHasConflictOfInterest(true);
            investigation.setConflictDetails("Investigator " + request.getNewInvestigatorId() + " is referenced as a related party/subject in this case.");

            if (Boolean.TRUE.equals(request.getAcknowledgeConflictOverride())) {
                if (!securityEvaluator.canOverrideTrustSafetyConflict()) {
                    throw new AccessDeniedException("Conflict of interest detected. Managerial override permission required.");
                }
                overrideApplied = true;
                investigation.setConflictOverrideApproved(true);
                investigation.setConflictOverrideById(actorId);
                investigation.setConflictOverrideByName(actorName);
                investigation.setConflictOverrideReason(request.getConflictOverrideReason() != null ? request.getConflictOverrideReason() : "Manager override acknowledged");
            } else {
                notificationService.notifyConflictFlagged(investigation, request.getNewInvestigatorId(), investigation.getConflictDetails());
                throw new IllegalStateException("Conflict of interest detected: investigator is associated with subject entity. Override required.");
            }
        }

        String previousInvestigatorId = investigation.getAssignedInvestigatorId();
        String previousInvestigatorName = investigation.getAssignedInvestigatorName();
        String previousTeamId = investigation.getAssignedTeamId();

        investigation.setAssignedInvestigatorId(request.getNewInvestigatorId());
        investigation.setAssignedInvestigatorName(request.getNewInvestigatorName() != null ? request.getNewInvestigatorName() : request.getNewInvestigatorId());
        if (request.getNewTeamId() != null) {
            investigation.setAssignedTeamId(request.getNewTeamId());
        }
        investigation.setAssignedAt(LocalDateTime.now());

        if ("OPEN".equals(investigation.getStatus()) || "AWAITING_TRIAGE".equals(investigation.getStatus())) {
            investigation.setStatus("ASSIGNED");
        }

        investigationRepository.save(investigation);

        // Record Assignment History
        TrustSafetyInvestigationAssignmentEntity assignmentEntity = TrustSafetyInvestigationAssignmentEntity.builder()
                .investigationId(investigation.getId())
                .investigationReference(investigation.getInvestigationReference())
                .previousInvestigatorId(previousInvestigatorId)
                .previousInvestigatorName(previousInvestigatorName)
                .newInvestigatorId(request.getNewInvestigatorId())
                .newInvestigatorName(investigation.getAssignedInvestigatorName())
                .previousTeamId(previousTeamId)
                .newTeamId(request.getNewTeamId())
                .assignedById(actorId)
                .assignedByName(actorName)
                .assignmentReason(request.getAssignmentReason())
                .conflictFlagged(conflictDetected)
                .conflictOverride(overrideApplied)
                .createdAt(LocalDateTime.now())
                .build();
        assignmentRepository.save(assignmentEntity);

        // Audit & Notification
        auditService.recordAuditEvent(
                investigation.getId(),
                investigation.getInvestigationReference(),
                previousInvestigatorId == null ? "INVESTIGATOR_ASSIGNED" : "INVESTIGATOR_REASSIGNED",
                null,
                investigation.getStatus(),
                actorId,
                actorName,
                String.format("Assigned investigator %s (Team: %s). Reason: %s", request.getNewInvestigatorId(), request.getNewTeamId(), request.getAssignmentReason()),
                String.format("{\"conflictFlagged\":%b,\"conflictOverride\":%b}", conflictDetected, overrideApplied)
        );

        notificationService.notifyInvestigatorAssigned(investigation, actorName);

        return mapToResponse(investigation);
    }

    @Override
    @Transactional
    public TrustSafetyInvestigationResponse transitionStatus(Long id, TransitionInvestigationStatusRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canTransitionTrustSafetyStatus()) {
            throw new AccessDeniedException("Access denied: cannot transition Trust and Safety status");
        }

        TrustSafetyInvestigationEntity investigation = investigationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Investigation not found with id: " + id));

        String currentStatus = investigation.getStatus();
        String targetStatus = request.getTargetStatus().toUpperCase();

        Set<String> allowedTargets = VALID_TRANSITIONS.get(currentStatus);
        if (allowedTargets == null || !allowedTargets.contains(targetStatus)) {
            throw new IllegalArgumentException("Invalid status transition from " + currentStatus + " to " + targetStatus);
        }

        investigation.setStatus(targetStatus);
        investigationRepository.save(investigation);

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Automated System";

        auditService.recordAuditEvent(
                investigation.getId(),
                investigation.getInvestigationReference(),
                "STATUS_TRANSITIONED",
                currentStatus,
                targetStatus,
                actorId,
                actorName,
                "Status transitioned from " + currentStatus + " to " + targetStatus + (request.getTransitionRationale() != null ? ". Rationale: " + request.getTransitionRationale() : ""),
                String.format("{\"from\":\"%s\",\"to\":\"%s\"}", currentStatus, targetStatus)
        );

        return mapToResponse(investigation);
    }

    @Override
    @Transactional
    public TrustSafetyInvestigationResponse escalateInvestigation(Long id, EscalateInvestigationRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canEscalateTrustSafetyInvestigation()) {
            throw new AccessDeniedException("Access denied: cannot escalate Trust and Safety investigation");
        }

        TrustSafetyInvestigationEntity investigation = investigationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Investigation not found with id: " + id));

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Automated System";

        String previousStatus = investigation.getStatus();
        investigation.setEscalated(true);
        investigation.setEscalatedAt(LocalDateTime.now());
        investigation.setEscalationReason(request.getEscalationReason());
        investigation.setEscalatedById(actorId);
        investigation.setEscalatedToRole(request.getTargetRole() != null ? request.getTargetRole() : "ROLE_SUPPORT_MANAGER");
        investigation.setStatus("ESCALATED");

        investigationRepository.save(investigation);

        auditService.recordAuditEvent(
                investigation.getId(),
                investigation.getInvestigationReference(),
                "INVESTIGATION_ESCALATED",
                previousStatus,
                "ESCALATED",
                actorId,
                actorName,
                "Investigation escalated to role " + investigation.getEscalatedToRole() + ". Reason: " + request.getEscalationReason(),
                String.format("{\"escalatedToRole\":\"%s\"}", investigation.getEscalatedToRole())
        );

        notificationService.notifyInvestigationEscalated(investigation, request.getEscalationReason(), investigation.getEscalatedToRole());

        return mapToResponse(investigation);
    }

    @Override
    @Transactional
    public TrustSafetyInvestigationResponse closeInvestigation(Long id, CloseInvestigationRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canCloseTrustSafetyInvestigation()) {
            throw new AccessDeniedException("Access denied: cannot close Trust and Safety investigation");
        }

        TrustSafetyInvestigationEntity investigation = investigationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Investigation not found with id: " + id));

        if (request.getClosureReason() == null || request.getClosureReason().isBlank()) {
            throw new IllegalArgumentException("Closure reason is required to close investigation");
        }
        if (request.getResolutionSummary() == null || request.getResolutionSummary().isBlank()) {
            throw new IllegalArgumentException("Resolution summary is required to close investigation");
        }

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Automated System";

        String fromStatus = investigation.getStatus();
        investigation.setStatus("CLOSED");
        investigation.setClosureReason(request.getClosureReason());
        investigation.setResolutionSummary(secretSanitizer.sanitize(request.getResolutionSummary()));
        investigation.setClosedAt(LocalDateTime.now());
        investigation.setClosedById(actorId);
        investigation.setClosedByName(actorName);

        investigationRepository.save(investigation);

        auditService.recordAuditEvent(
                investigation.getId(),
                investigation.getInvestigationReference(),
                "INVESTIGATION_CLOSED",
                fromStatus,
                "CLOSED",
                actorId,
                actorName,
                "Closed investigation with reason: " + request.getClosureReason(),
                String.format("{\"closureReason\":\"%s\"}", request.getClosureReason())
        );

        return mapToResponse(investigation);
    }

    @Override
    @Transactional
    public TrustSafetyInvestigationResponse reopenInvestigation(Long id, ReopenInvestigationRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canReopenTrustSafetyInvestigation()) {
            throw new AccessDeniedException("Access denied: cannot reopen Trust and Safety investigation");
        }

        TrustSafetyInvestigationEntity investigation = investigationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Investigation not found with id: " + id));

        if (!"CLOSED".equals(investigation.getStatus()) && !"RESOLVED".equals(investigation.getStatus())) {
            throw new IllegalStateException("Only CLOSED or RESOLVED investigations can be reopened. Current status: " + investigation.getStatus());
        }

        if (request.getReopeningReason() == null || request.getReopeningReason().isBlank()) {
            throw new IllegalArgumentException("Reopening reason is required");
        }

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Automated System";

        String fromStatus = investigation.getStatus();

        // Preserve previous closure details
        investigation.setPreviousClosureReason(investigation.getClosureReason());
        investigation.setPreviousResolutionSummary(investigation.getResolutionSummary());

        investigation.setStatus("REOPENED");
        investigation.setReopenedAt(LocalDateTime.now());
        investigation.setReopenedById(actorId);
        investigation.setReopenedByName(actorName);
        investigation.setReopeningReason(request.getReopeningReason());

        // Clear current closure markers
        investigation.setClosureReason(null);
        investigation.setResolutionSummary(null);
        investigation.setClosedAt(null);
        investigation.setClosedById(null);
        investigation.setClosedByName(null);

        investigationRepository.save(investigation);

        auditService.recordAuditEvent(
                investigation.getId(),
                investigation.getInvestigationReference(),
                "INVESTIGATION_REOPENED",
                fromStatus,
                "REOPENED",
                actorId,
                actorName,
                "Reopened investigation. Reason: " + request.getReopeningReason(),
                String.format("{\"reopeningReason\":\"%s\",\"previousClosureReason\":\"%s\"}", request.getReopeningReason(), investigation.getPreviousClosureReason())
        );

        return mapToResponse(investigation);
    }

    @Override
    @Transactional
    public TrustSafetyInvestigationResponse overrideConflict(Long id, OverrideConflictRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canOverrideTrustSafetyConflict()) {
            throw new AccessDeniedException("Access denied: Managerial authority required to override conflict of interest");
        }

        TrustSafetyInvestigationEntity investigation = investigationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Investigation not found with id: " + id));

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Automated System";

        investigation.setConflictOverrideApproved(true);
        investigation.setConflictOverrideById(actorId);
        investigation.setConflictOverrideByName(actorName);
        investigation.setConflictOverrideReason(request.getConflictOverrideReason());

        investigationRepository.save(investigation);

        auditService.recordAuditEvent(
                investigation.getId(),
                investigation.getInvestigationReference(),
                "CONFLICT_OVERRIDDEN",
                investigation.getStatus(),
                investigation.getStatus(),
                actorId,
                actorName,
                "Conflict of interest overridden by manager " + actorName + ". Reason: " + request.getConflictOverrideReason(),
                String.format("{\"overrideReason\":\"%s\"}", request.getConflictOverrideReason())
        );

        return mapToResponse(investigation);
    }

    @Override
    @Transactional
    public InvestigationNoteResponse addNote(Long id, CreateInvestigationNoteRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canAddTrustSafetyNote()) {
            throw new AccessDeniedException("Access denied: cannot add Trust and Safety investigation note");
        }

        TrustSafetyInvestigationEntity investigation = investigationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Investigation not found with id: " + id));

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Automated System";

        String sanitizedContent = secretSanitizer.sanitize(request.getContent());
        String confidentiality = request.getConfidentialityLevel() != null ? request.getConfidentialityLevel() : investigation.getConfidentialityLevel();
        String noteType = request.getNoteType() != null ? request.getNoteType() : "INTERNAL_NOTE";

        TrustSafetyInvestigationNoteEntity note = TrustSafetyInvestigationNoteEntity.builder()
                .investigationId(investigation.getId())
                .investigationReference(investigation.getInvestigationReference())
                .authorId(actorId)
                .authorName(actorName)
                .noteType(noteType)
                .content(sanitizedContent)
                .confidentialityLevel(confidentiality)
                .isImmutable(true)
                .createdAt(LocalDateTime.now())
                .build();

        TrustSafetyInvestigationNoteEntity saved = noteRepository.save(note);

        auditService.recordAuditEvent(
                investigation.getId(),
                investigation.getInvestigationReference(),
                "NOTE_ADDED",
                investigation.getStatus(),
                investigation.getStatus(),
                actorId,
                actorName,
                "Added confidential investigation note of type: " + noteType,
                String.format("{\"noteId\":%d,\"noteType\":\"%s\"}", saved.getId(), noteType)
        );

        return mapToNoteResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InvestigationNoteResponse> getNotes(Long id, UserPrincipal principal) {
        TrustSafetyInvestigationEntity investigation = investigationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Investigation not found with id: " + id));

        enforceObjectLevelAccess(investigation, principal);

        return noteRepository.findByInvestigationIdOrderByCreatedAtDesc(id)
                .stream()
                .map(this::mapToNoteResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public RelatedEntityResponse addRelatedEntity(Long id, AddRelatedEntityRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canCreateTrustSafetyInvestigation()) {
            throw new AccessDeniedException("Access denied: cannot add related entities");
        }

        TrustSafetyInvestigationEntity investigation = investigationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Investigation not found with id: " + id));

        String creatorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        return addRelatedEntityInternal(investigation, request, creatorId);
    }

    private RelatedEntityResponse addRelatedEntityInternal(TrustSafetyInvestigationEntity investigation, AddRelatedEntityRequest request, String creatorId) {
        TrustSafetyRelatedEntity related = TrustSafetyRelatedEntity.builder()
                .investigationId(investigation.getId())
                .investigationReference(investigation.getInvestigationReference())
                .entityType(request.getEntityType())
                .entityId(request.getEntityId())
                .entityName(request.getEntityName())
                .relationshipRole(request.getRelationshipRole() != null ? request.getRelationshipRole() : "SUBJECT")
                .notes(request.getNotes())
                .createdById(creatorId)
                .createdAt(LocalDateTime.now())
                .build();

        TrustSafetyRelatedEntity saved = relatedEntityRepository.save(related);

        auditService.recordAuditEvent(
                investigation.getId(),
                investigation.getInvestigationReference(),
                "RELATED_ENTITY_ADDED",
                investigation.getStatus(),
                investigation.getStatus(),
                creatorId,
                "Investigator",
                String.format("Added related entity %s (%s)", request.getEntityId(), request.getEntityType()),
                String.format("{\"entityType\":\"%s\",\"entityId\":\"%s\"}", request.getEntityType(), request.getEntityId())
        );

        return mapToRelatedEntityResponse(saved);
    }

    @Override
    @Transactional
    public void removeRelatedEntity(Long id, Long relatedEntityId, UserPrincipal principal) {
        if (!securityEvaluator.canCreateTrustSafetyInvestigation()) {
            throw new AccessDeniedException("Access denied: cannot remove related entity");
        }

        TrustSafetyInvestigationEntity investigation = investigationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Investigation not found with id: " + id));

        TrustSafetyRelatedEntity related = relatedEntityRepository.findById(relatedEntityId)
                .orElseThrow(() -> new ResourceNotFoundException("Related entity not found with id: " + relatedEntityId));

        relatedEntityRepository.delete(related);

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        auditService.recordAuditEvent(
                investigation.getId(),
                investigation.getInvestigationReference(),
                "RELATED_ENTITY_REMOVED",
                investigation.getStatus(),
                investigation.getStatus(),
                actorId,
                "Investigator",
                String.format("Removed related entity %s (%s)", related.getEntityId(), related.getEntityType()),
                String.format("{\"entityType\":\"%s\",\"entityId\":\"%s\"}", related.getEntityType(), related.getEntityId())
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<RelatedEntityResponse> getRelatedEntities(Long id, UserPrincipal principal) {
        TrustSafetyInvestigationEntity investigation = investigationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Investigation not found with id: " + id));

        enforceObjectLevelAccess(investigation, principal);

        return relatedEntityRepository.findByInvestigationId(id)
                .stream()
                .map(this::mapToRelatedEntityResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public EvidenceReferenceResponse addEvidenceReference(Long id, AddEvidenceReferenceRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canCreateTrustSafetyInvestigation()) {
            throw new AccessDeniedException("Access denied: cannot add evidence reference");
        }

        TrustSafetyInvestigationEntity investigation = investigationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Investigation not found with id: " + id));

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Automated System";

        TrustSafetyEvidenceReferenceEntity evidence = TrustSafetyEvidenceReferenceEntity.builder()
                .investigationId(investigation.getId())
                .investigationReference(investigation.getInvestigationReference())
                .evidenceType(request.getEvidenceType() != null ? request.getEvidenceType() : "SCREENSHOT")
                .title(request.getTitle())
                .uriOrReference(request.getUriOrReference())
                .description(request.getDescription())
                .hashOrFingerprint(request.getHashOrFingerprint())
                .uploadedById(actorId)
                .uploadedByName(actorName)
                .createdAt(LocalDateTime.now())
                .build();

        TrustSafetyEvidenceReferenceEntity saved = evidenceReferenceRepository.save(evidence);

        auditService.recordAuditEvent(
                investigation.getId(),
                investigation.getInvestigationReference(),
                "EVIDENCE_REFERENCE_ADDED",
                investigation.getStatus(),
                investigation.getStatus(),
                actorId,
                actorName,
                "Attached preliminary evidence reference: " + request.getTitle(),
                String.format("{\"evidenceId\":%d,\"title\":\"%s\"}", saved.getId(), request.getTitle())
        );

        return mapToEvidenceResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EvidenceReferenceResponse> getEvidenceReferences(Long id, UserPrincipal principal) {
        TrustSafetyInvestigationEntity investigation = investigationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Investigation not found with id: " + id));

        enforceObjectLevelAccess(investigation, principal);

        return evidenceReferenceRepository.findByInvestigationIdOrderByCreatedAtDesc(id)
                .stream()
                .map(this::mapToEvidenceResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<InvestigationAssignmentResponse> getAssignmentHistory(Long id, UserPrincipal principal) {
        TrustSafetyInvestigationEntity investigation = investigationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Investigation not found with id: " + id));

        enforceObjectLevelAccess(investigation, principal);

        return assignmentRepository.findByInvestigationIdOrderByCreatedAtDesc(id)
                .stream()
                .map(this::mapToAssignmentResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<InvestigationAuditDto> getAuditEvents(Long id, UserPrincipal principal) {
        TrustSafetyInvestigationEntity investigation = investigationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Investigation not found with id: " + id));

        enforceObjectLevelAccess(investigation, principal);

        return auditService.getAuditsByInvestigationId(id);
    }

    @Override
    @Transactional(readOnly = true)
    public TrustSafetyDashboardStatsDto getDashboardStats(UserPrincipal principal) {
        if (!securityEvaluator.canViewTrustSafetyDashboard()) {
            throw new AccessDeniedException("Access denied to Trust and Safety dashboard stats");
        }

        String principalId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "";

        return TrustSafetyDashboardStatsDto.builder()
                .openInvestigations(investigationRepository.countOpenInvestigations())
                .criticalSeverityCount(investigationRepository.countCriticalInvestigations())
                .overdueCount(investigationRepository.countOverdueInvestigations(LocalDateTime.now()))
                .awaitingReviewCount(investigationRepository.countAwaitingReviewInvestigations())
                .escalatedCount(investigationRepository.countEscalatedInvestigations())
                .closedCount(investigationRepository.countClosedInvestigations())
                .myAssignedCount(investigationRepository.countMyAssignedInvestigations(principalId))
                .build();
    }

    // --- Private Helper Methods ---

    private void enforceObjectLevelAccess(TrustSafetyInvestigationEntity entity, UserPrincipal principal) {
        boolean authorized = securityEvaluator.canViewTrustSafetyInvestigation(
                entity.getId(),
                entity.getConfidentialityLevel(),
                entity.getAssignedInvestigatorId()
        );
        if (!authorized) {
            throw new AccessDeniedException("Object-level authorization denied for Trust & Safety investigation: " + entity.getInvestigationReference());
        }
    }

    private boolean checkConflictOfInterest(TrustSafetyInvestigationEntity investigation, String candidateInvestigatorId) {
        if (candidateInvestigatorId == null || candidateInvestigatorId.isBlank()) {
            return false;
        }

        // 1. Investigator cannot investigate themselves if they are the creator or subject
        if (candidateInvestigatorId.equalsIgnoreCase(investigation.getCreatedById())) {
            return true;
        }

        // 2. Investigator cannot investigate if they are listed as a related USER with role SUBJECT or REPORTED_ENTITY
        List<TrustSafetyRelatedEntity> relatedEntities = relatedEntityRepository.findByInvestigationId(investigation.getId());
        for (TrustSafetyRelatedEntity entity : relatedEntities) {
            if ("USER".equalsIgnoreCase(entity.getEntityType()) && candidateInvestigatorId.equalsIgnoreCase(entity.getEntityId())) {
                return true;
            }
        }

        return false;
    }

    private int calculateDefaultSlaDays(String severity) {
        if (severity == null) return 7;
        return switch (severity.toUpperCase()) {
            case "CRITICAL" -> 1;
            case "HIGH" -> 3;
            case "MEDIUM" -> 7;
            case "LOW" -> 14;
            default -> 7;
        };
    }

    private synchronized String generateInvestigationReference() {
        int currentYear = Year.now().getValue();
        long count = investigationRepository.count() + 1;
        String candidate = String.format("TSI-%d-%04d", currentYear, count);
        while (investigationRepository.existsByInvestigationReference(candidate)) {
            count++;
            candidate = String.format("TSI-%d-%04d", currentYear, count);
        }
        return candidate;
    }

    private TrustSafetyInvestigationResponse mapToResponse(TrustSafetyInvestigationEntity entity) {
        boolean isOverdue = entity.getDueDate() != null &&
                entity.getDueDate().isBefore(LocalDateTime.now()) &&
                !"CLOSED".equals(entity.getStatus()) &&
                !"RESOLVED".equals(entity.getStatus());

        long noteCount = noteRepository.countByInvestigationId(entity.getId());
        long relatedEntityCount = relatedEntityRepository.countByInvestigationId(entity.getId());
        long evidenceCount = evidenceReferenceRepository.countByInvestigationId(entity.getId());

        return TrustSafetyInvestigationResponse.builder()
                .id(entity.getId())
                .investigationReference(entity.getInvestigationReference())
                .title(entity.getTitle())
                .category(entity.getCategory())
                .initialSummary(entity.getInitialSummary())
                .status(entity.getStatus())
                .severity(entity.getSeverity())
                .priority(entity.getPriority())
                .confidentialityLevel(entity.getConfidentialityLevel())
                .reportingSource(entity.getReportingSource())
                .assignedInvestigatorId(entity.getAssignedInvestigatorId())
                .assignedInvestigatorName(entity.getAssignedInvestigatorName())
                .assignedTeamId(entity.getAssignedTeamId())
                .assignedTeamName(entity.getAssignedTeamName())
                .assignedAt(entity.getAssignedAt())
                .dueDate(entity.getDueDate())
                .isOverdue(isOverdue)
                .escalated(entity.getEscalated())
                .escalatedAt(entity.getEscalatedAt())
                .escalationReason(entity.getEscalationReason())
                .escalatedById(entity.getEscalatedById())
                .escalatedToRole(entity.getEscalatedToRole())
                .resolutionSummary(entity.getResolutionSummary())
                .closureReason(entity.getClosureReason())
                .closedAt(entity.getClosedAt())
                .closedById(entity.getClosedById())
                .closedByName(entity.getClosedByName())
                .reopenedAt(entity.getReopenedAt())
                .reopenedById(entity.getReopenedById())
                .reopenedByName(entity.getReopenedByName())
                .reopeningReason(entity.getReopeningReason())
                .previousClosureReason(entity.getPreviousClosureReason())
                .previousResolutionSummary(entity.getPreviousResolutionSummary())
                .hasConflictOfInterest(entity.getHasConflictOfInterest())
                .conflictDetails(entity.getConflictDetails())
                .conflictOverrideApproved(entity.getConflictOverrideApproved())
                .conflictOverrideById(entity.getConflictOverrideById())
                .conflictOverrideByName(entity.getConflictOverrideByName())
                .conflictOverrideReason(entity.getConflictOverrideReason())
                .createdById(entity.getCreatedById())
                .createdByName(entity.getCreatedByName())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .noteCount(noteCount)
                .relatedEntityCount(relatedEntityCount)
                .evidenceReferenceCount(evidenceCount)
                .build();
    }

    private InvestigationNoteResponse mapToNoteResponse(TrustSafetyInvestigationNoteEntity entity) {
        return InvestigationNoteResponse.builder()
                .id(entity.getId())
                .investigationId(entity.getInvestigationId())
                .investigationReference(entity.getInvestigationReference())
                .authorId(entity.getAuthorId())
                .authorName(entity.getAuthorName())
                .noteType(entity.getNoteType())
                .content(entity.getContent())
                .confidentialityLevel(entity.getConfidentialityLevel())
                .isImmutable(entity.getIsImmutable())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private RelatedEntityResponse mapToRelatedEntityResponse(TrustSafetyRelatedEntity entity) {
        return RelatedEntityResponse.builder()
                .id(entity.getId())
                .investigationId(entity.getInvestigationId())
                .investigationReference(entity.getInvestigationReference())
                .entityType(entity.getEntityType())
                .entityId(entity.getEntityId())
                .entityName(entity.getEntityName())
                .relationshipRole(entity.getRelationshipRole())
                .notes(entity.getNotes())
                .createdById(entity.getCreatedById())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private EvidenceReferenceResponse mapToEvidenceResponse(TrustSafetyEvidenceReferenceEntity entity) {
        return EvidenceReferenceResponse.builder()
                .id(entity.getId())
                .investigationId(entity.getInvestigationId())
                .investigationReference(entity.getInvestigationReference())
                .evidenceType(entity.getEvidenceType())
                .title(entity.getTitle())
                .uriOrReference(entity.getUriOrReference())
                .description(entity.getDescription())
                .hashOrFingerprint(entity.getHashOrFingerprint())
                .uploadedById(entity.getUploadedById())
                .uploadedByName(entity.getUploadedByName())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private InvestigationAssignmentResponse mapToAssignmentResponse(TrustSafetyInvestigationAssignmentEntity entity) {
        return InvestigationAssignmentResponse.builder()
                .id(entity.getId())
                .investigationId(entity.getInvestigationId())
                .investigationReference(entity.getInvestigationReference())
                .previousInvestigatorId(entity.getPreviousInvestigatorId())
                .previousInvestigatorName(entity.getPreviousInvestigatorName())
                .newInvestigatorId(entity.getNewInvestigatorId())
                .newInvestigatorName(entity.getNewInvestigatorName())
                .previousTeamId(entity.getPreviousTeamId())
                .newTeamId(entity.getNewTeamId())
                .assignedById(entity.getAssignedById())
                .assignedByName(entity.getAssignedByName())
                .assignmentReason(entity.getAssignmentReason())
                .conflictFlagged(entity.getConflictFlagged())
                .conflictOverride(entity.getConflictOverride())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
