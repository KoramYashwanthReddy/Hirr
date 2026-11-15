package com.hyrrapp.modules.support.technical.service.impl;

import com.hyrrapp.modules.support.technical.dto.*;
import com.hyrrapp.modules.support.technical.entity.*;
import com.hyrrapp.modules.support.technical.repository.*;
import com.hyrrapp.modules.support.technical.service.DiagnosticCaseService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.Year;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class DiagnosticCaseServiceImpl implements DiagnosticCaseService {

    private final SupportDiagnosticCaseRepository caseRepository;
    private final SupportDiagnosticInvestigationEntryRepository entryRepository;
    private final SupportDiagnosticEvidenceRepository evidenceRepository;
    private final SupportDiagnosticCaseRelationshipRepository relationshipRepository;
    private final SupportDiagnosticHandoffRepository handoffRepository;
    private final SupportDiagnosticCaseActivityRepository activityRepository;
    private final SupportTicketService supportTicketService;

    private static final Set<String> TERMINAL_STATUSES = Set.of("RESOLVED", "CLOSED");
    private static final Set<String> VALID_STATUSES = Set.of(
            "OPEN", "TRIAGED", "IN_PROGRESS", "WAITING_FOR_INFORMATION",
            "WAITING_FOR_INTERNAL_HANDOFF", "RESOLVED", "CLOSED"
    );
    private static final Set<String> VALID_SEVERITIES = Set.of("CRITICAL", "HIGH", "MEDIUM", "LOW");
    private static final Set<String> VALID_PRIORITIES = Set.of("P1", "P2", "P3", "P4");
    private static final Set<String> VALID_RESOLUTION_CAUSE_TYPES = Set.of(
            "CONFIRMED_DEFECT", "SUSPECTED_CAUSE", "WORKAROUND_APPLIED",
            "CONFIGURATION_CORRECTION", "USER_GUIDANCE", "UNABLE_TO_REPRODUCE",
            "THIRD_PARTY_ISSUE", "NOT_A_DEFECT"
    );
    private static final Set<String> VALID_ENTRY_TYPES = Set.of(
            "OBSERVATION", "HYPOTHESIS", "REPRODUCTION_ATTEMPT", "TEST_RESULT",
            "FINDING", "INVESTIGATION_NOTE", "HANDOFF_NOTE", "RESOLUTION_NOTE"
    );
    private static final Set<String> VALID_EVIDENCE_TYPES = Set.of(
            "LOG_SNIPPET", "STACK_TRACE", "HTTP_PAYLOAD", "REPRODUCTION_STEPS",
            "SCREENSHOT_OR_FILE", "DATABASE_QUERY_RESULT", "METRIC_SNAPSHOT", "EXTERNAL_URL"
    );
    private static final Set<String> VALID_RELATIONSHIP_TYPES = Set.of(
            "RELATED_TO", "DUPLICATE_OF", "BLOCKED_BY", "BLOCKS", "FOLLOW_UP_TO", "SAME_SYMPTOM_AS"
    );

    @Override
    @Transactional(readOnly = true)
    public TechnicalWorkspaceMetricsDto getWorkspaceMetrics(String engineerId) {
        long totalCases = caseRepository.count();
        long openCases = caseRepository.countByStatus("OPEN");
        long triagedCases = caseRepository.countByStatus("TRIAGED");
        long inProgressCases = caseRepository.countByStatus("IN_PROGRESS");
        long waitingCases = caseRepository.countByStatus("WAITING_FOR_INFORMATION")
                + caseRepository.countByStatus("WAITING_FOR_INTERNAL_HANDOFF");
        long resolvedCases = caseRepository.countByStatus("RESOLVED");
        long closedCases = caseRepository.countByStatus("CLOSED");

        long myActiveCases = 0;
        long pendingHandoffsToMe = 0;
        if (engineerId != null && !engineerId.isBlank()) {
            myActiveCases = caseRepository.countByAssignedEngineerIdAndStatusNotIn(engineerId, TERMINAL_STATUSES);
            pendingHandoffsToMe = handoffRepository.countByToEngineerIdAndStatus(engineerId, "PENDING");
        }

        long unassignedCases = caseRepository.countByAssignedEngineerIdIsNullAndStatusNotIn(TERMINAL_STATUSES);
        long criticalCases = caseRepository.countBySeverityAndStatusNotIn("CRITICAL", TERMINAL_STATUSES);
        long highCases = caseRepository.countBySeverityAndStatusNotIn("HIGH", TERMINAL_STATUSES);
        long p1Cases = caseRepository.countByPriorityAndStatusNotIn("P1", TERMINAL_STATUSES);
        long p2Cases = caseRepository.countByPriorityAndStatusNotIn("P2", TERMINAL_STATUSES);
        long totalPendingHandoffs = handoffRepository.countByStatus("PENDING");

        List<SupportDiagnosticCaseEntity> allCases = caseRepository.findAll();
        Map<String, Long> casesByCategory = allCases.stream()
                .collect(Collectors.groupingBy(SupportDiagnosticCaseEntity::getCategory, Collectors.counting()));
        Map<String, Long> casesByReproduction = allCases.stream()
                .collect(Collectors.groupingBy(SupportDiagnosticCaseEntity::getReproductionStatus, Collectors.counting()));

        return TechnicalWorkspaceMetricsDto.builder()
                .totalCases(totalCases)
                .openCases(openCases)
                .triagedCases(triagedCases)
                .inProgressCases(inProgressCases)
                .waitingCases(waitingCases)
                .resolvedCases(resolvedCases)
                .closedCases(closedCases)
                .myActiveCases(myActiveCases)
                .unassignedCases(unassignedCases)
                .criticalSeverityCases(criticalCases)
                .highSeverityCases(highCases)
                .p1PriorityCases(p1Cases)
                .p2PriorityCases(p2Cases)
                .pendingHandoffsToMe(pendingHandoffsToMe)
                .totalPendingHandoffs(totalPendingHandoffs)
                .casesByCategory(casesByCategory)
                .casesByReproductionStatus(casesByReproduction)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DiagnosticCaseDto> searchCases(
            String status,
            String severity,
            String priority,
            String category,
            String assignedEngineerId,
            String owningTeamId,
            String search,
            Pageable pageable
    ) {
        String cleanStatus = (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) ? status.toUpperCase() : null;
        String cleanSeverity = (severity != null && !severity.isBlank() && !"ALL".equalsIgnoreCase(severity)) ? severity.toUpperCase() : null;
        String cleanPriority = (priority != null && !priority.isBlank() && !"ALL".equalsIgnoreCase(priority)) ? priority.toUpperCase() : null;
        String cleanCategory = (category != null && !category.isBlank() && !"ALL".equalsIgnoreCase(category)) ? category.toUpperCase() : null;
        String cleanEngineer = (assignedEngineerId != null && !assignedEngineerId.isBlank()) ? assignedEngineerId : null;
        String cleanTeam = (owningTeamId != null && !owningTeamId.isBlank()) ? owningTeamId : null;
        String cleanSearch = (search != null && !search.isBlank()) ? search.trim() : null;

        Page<SupportDiagnosticCaseEntity> page = caseRepository.searchCases(
                cleanStatus, cleanSeverity, cleanPriority, cleanCategory, cleanEngineer, cleanTeam, cleanSearch, pageable
        );

        List<DiagnosticCaseDto> dtos = page.getContent().stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());

        return new PageImpl<>(dtos, pageable, page.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DiagnosticCaseDto> getMyCases(String engineerId, Pageable pageable) {
        return searchCases(null, null, null, null, engineerId, null, null, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DiagnosticCaseDto> getUnassignedCases(Pageable pageable) {
        return searchCases(null, null, null, null, null, null, null, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public DiagnosticCaseDto getCaseById(String caseId) {
        SupportDiagnosticCaseEntity entity = caseRepository.findByCaseId(caseId)
                .orElseThrow(() -> new NoSuchElementException("Diagnostic case not found with ID: " + caseId));
        return mapToDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public DiagnosticCaseDto getCaseByReference(String caseReference) {
        SupportDiagnosticCaseEntity entity = caseRepository.findByCaseReference(caseReference)
                .orElseThrow(() -> new NoSuchElementException("Diagnostic case not found with reference: " + caseReference));
        return mapToDto(entity);
    }

    @Override
    @Transactional
    public DiagnosticCaseDto createCase(CreateDiagnosticCaseRequest request, String createdBy) {
        if (request.getTitle() == null || request.getTitle().isBlank()) {
            throw new IllegalArgumentException("Case title is required");
        }
        if (request.getDescription() == null || request.getDescription().isBlank()) {
            throw new IllegalArgumentException("Case description is required");
        }

        if (request.getTicketReference() != null && !request.getTicketReference().isBlank()) {
            Optional<TicketDto> ticketOpt = supportTicketService.findTicketByReference(request.getTicketReference().trim());
            if (ticketOpt.isEmpty()) {
                throw new IllegalArgumentException("Referenced ticket not found: " + request.getTicketReference());
            }
        }

        String caseId = "CASE-TECH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String caseReference = generateUniqueCaseReference();

        String severity = (request.getSeverity() != null && VALID_SEVERITIES.contains(request.getSeverity().toUpperCase()))
                ? request.getSeverity().toUpperCase() : "MEDIUM";
        String priority = (request.getPriority() != null && VALID_PRIORITIES.contains(request.getPriority().toUpperCase()))
                ? request.getPriority().toUpperCase() : "P3";
        String category = (request.getCategory() != null && !request.getCategory().isBlank())
                ? request.getCategory().toUpperCase() : "SYSTEM_ERROR";
        String environment = (request.getEnvironment() != null && !request.getEnvironment().isBlank())
                ? request.getEnvironment().toUpperCase() : "PRODUCTION";
        String reproStatus = (request.getReproductionStatus() != null && !request.getReproductionStatus().isBlank())
                ? request.getReproductionStatus().toUpperCase() : "NOT_ATTEMPTED";

        String initialStatus = (request.getAssignedEngineerId() != null && !request.getAssignedEngineerId().isBlank())
                ? "TRIAGED" : "OPEN";

        SupportDiagnosticCaseEntity entity = SupportDiagnosticCaseEntity.builder()
                .caseId(caseId)
                .caseReference(caseReference)
                .ticketReference(request.getTicketReference() != null ? request.getTicketReference().trim() : null)
                .title(request.getTitle().trim())
                .description(request.getDescription().trim())
                .companyId(request.getCompanyId())
                .category(category)
                .severity(severity)
                .priority(priority)
                .status(initialStatus)
                .assignedEngineerId(request.getAssignedEngineerId())
                .assignedEngineerName(request.getAssignedEngineerName())
                .owningTeamId(request.getOwningTeamId())
                .owningTeamName(request.getOwningTeamName())
                .environment(environment)
                .affectedFeature(request.getAffectedFeature())
                .reproductionStatus(reproStatus)
                .dueAt(request.getDueAt())
                .reopenCount(0)
                .createdBy(createdBy != null ? createdBy : "system")
                .build();

        SupportDiagnosticCaseEntity saved = caseRepository.save(entity);

        logActivity(saved.getCaseId(), "CREATED", createdBy, createdBy, "SUPPORT_ENGINEER",
                null, initialStatus, "Case opened with reference " + caseReference);

        if (saved.getAssignedEngineerId() != null) {
            logActivity(saved.getCaseId(), "ASSIGNED", createdBy, createdBy, "SUPPORT_ENGINEER",
                    null, saved.getAssignedEngineerId(), "Assigned to " + saved.getAssignedEngineerName());
        }

        log.info("Created diagnostic case reference={} id={} for ticket={}", caseReference, caseId, request.getTicketReference());
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public DiagnosticCaseDto updateCase(String caseId, UpdateDiagnosticCaseRequest request, String updatedBy) {
        SupportDiagnosticCaseEntity entity = caseRepository.findByCaseId(caseId)
                .orElseThrow(() -> new NoSuchElementException("Diagnostic case not found with ID: " + caseId));

        if (request.getTitle() != null && !request.getTitle().isBlank()) {
            entity.setTitle(request.getTitle().trim());
        }
        if (request.getDescription() != null && !request.getDescription().isBlank()) {
            entity.setDescription(request.getDescription().trim());
        }
        if (request.getCategory() != null && !request.getCategory().isBlank()) {
            entity.setCategory(request.getCategory().toUpperCase());
        }
        if (request.getSeverity() != null && VALID_SEVERITIES.contains(request.getSeverity().toUpperCase())) {
            entity.setSeverity(request.getSeverity().toUpperCase());
        }
        if (request.getPriority() != null && VALID_PRIORITIES.contains(request.getPriority().toUpperCase())) {
            entity.setPriority(request.getPriority().toUpperCase());
        }
        if (request.getEnvironment() != null && !request.getEnvironment().isBlank()) {
            entity.setEnvironment(request.getEnvironment().toUpperCase());
        }
        if (request.getAffectedFeature() != null) {
            entity.setAffectedFeature(request.getAffectedFeature().trim());
        }
        if (request.getReproductionStatus() != null && !request.getReproductionStatus().isBlank()) {
            entity.setReproductionStatus(request.getReproductionStatus().toUpperCase());
        }
        if (request.getDueAt() != null) {
            entity.setDueAt(request.getDueAt());
        }

        SupportDiagnosticCaseEntity saved = caseRepository.save(entity);
        logActivity(caseId, "UPDATED", updatedBy, updatedBy, "SUPPORT_ENGINEER",
                null, null, "Updated case properties");

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public DiagnosticCaseDto assignCase(String caseId, AssignDiagnosticCaseRequest request, String actorId, String actorName, String actorRole) {
        SupportDiagnosticCaseEntity entity = caseRepository.findByCaseId(caseId)
                .orElseThrow(() -> new NoSuchElementException("Diagnostic case not found with ID: " + caseId));

        String prevAssignee = entity.getAssignedEngineerId();
        entity.setAssignedEngineerId(request.getAssignedEngineerId());
        entity.setAssignedEngineerName(request.getAssignedEngineerName());

        if (request.getOwningTeamId() != null) {
            entity.setOwningTeamId(request.getOwningTeamId());
            entity.setOwningTeamName(request.getOwningTeamName());
        }

        if ("OPEN".equals(entity.getStatus()) && request.getAssignedEngineerId() != null) {
            entity.setStatus("TRIAGED");
        }

        SupportDiagnosticCaseEntity saved = caseRepository.save(entity);
        logActivity(caseId, "ASSIGNED", actorId, actorName, actorRole,
                prevAssignee, request.getAssignedEngineerId(),
                "Reassigned to " + request.getAssignedEngineerName() + " (" + request.getAssignedEngineerId() + ")");

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public DiagnosticCaseDto transitionStatus(String caseId, String targetStatus, String reason, String actorId, String actorName, String actorRole) {
        SupportDiagnosticCaseEntity entity = caseRepository.findByCaseId(caseId)
                .orElseThrow(() -> new NoSuchElementException("Diagnostic case not found with ID: " + caseId));

        String currentStatus = entity.getStatus();
        String normalizedTarget = targetStatus != null ? targetStatus.toUpperCase() : "";

        if (!VALID_STATUSES.contains(normalizedTarget)) {
            throw new IllegalArgumentException("Invalid target case status: " + targetStatus);
        }

        if (currentStatus.equals(normalizedTarget)) {
            return mapToDto(entity);
        }

        validateTransitionAllowed(currentStatus, normalizedTarget);

        if ("RESOLVED".equals(normalizedTarget)) {
            if (entity.getResolutionCauseType() == null || entity.getResolutionNotes() == null) {
                throw new IllegalStateException("Cannot transition case to RESOLVED without resolution documentation. Use resolve API.");
            }
        }

        entity.setStatus(normalizedTarget);
        SupportDiagnosticCaseEntity saved = caseRepository.save(entity);

        logActivity(caseId, "STATUS_CHANGED", actorId, actorName, actorRole,
                currentStatus, normalizedTarget, reason != null ? reason : "Status transitioned to " + normalizedTarget);

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public InvestigationEntryDto addInvestigationEntry(String caseId, CreateInvestigationEntryRequest request, String authorId, String authorName) {
        SupportDiagnosticCaseEntity caseEntity = caseRepository.findByCaseId(caseId)
                .orElseThrow(() -> new NoSuchElementException("Diagnostic case not found with ID: " + caseId));

        if (request.getSummary() == null || request.getSummary().isBlank()) {
            throw new IllegalArgumentException("Summary is required for investigation note");
        }

        String entryType = (request.getEntryType() != null && VALID_ENTRY_TYPES.contains(request.getEntryType().toUpperCase()))
                ? request.getEntryType().toUpperCase() : "INVESTIGATION_NOTE";

        String visibility = "CUSTOMER_VISIBLE".equalsIgnoreCase(request.getVisibility()) ? "CUSTOMER_VISIBLE" : "INTERNAL_ONLY";

        String entryId = "ENTRY-TECH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        SupportDiagnosticInvestigationEntryEntity entry = SupportDiagnosticInvestigationEntryEntity.builder()
                .entryId(entryId)
                .caseId(caseEntity.getCaseId())
                .entryType(entryType)
                .summary(request.getSummary().trim())
                .details(request.getDetails())
                .visibility(visibility)
                .authorId(authorId != null ? authorId : "system")
                .authorName(authorName != null ? authorName : "System")
                .build();

        SupportDiagnosticInvestigationEntryEntity saved = entryRepository.save(entry);

        if ("OPEN".equals(caseEntity.getStatus()) || "TRIAGED".equals(caseEntity.getStatus())) {
            caseEntity.setStatus("IN_PROGRESS");
            caseRepository.save(caseEntity);
        }

        logActivity(caseId, "NOTE_ADDED", authorId, authorName, "SUPPORT_ENGINEER",
                null, entryType, "Added " + entryType + ": " + request.getSummary());

        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InvestigationEntryDto> getInvestigationEntries(String caseId, boolean customerFacingOnly) {
        List<SupportDiagnosticInvestigationEntryEntity> list;
        if (customerFacingOnly) {
            list = entryRepository.findByCaseIdAndVisibilityOrderByCreatedAtAsc(caseId, "CUSTOMER_VISIBLE");
        } else {
            list = entryRepository.findByCaseIdOrderByCreatedAtAsc(caseId);
        }
        return list.stream().map(this::mapToDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public EvidenceReferenceDto addEvidence(String caseId, AddEvidenceReferenceRequest request, String authorId, String authorName) {
        SupportDiagnosticCaseEntity caseEntity = caseRepository.findByCaseId(caseId)
                .orElseThrow(() -> new NoSuchElementException("Diagnostic case not found with ID: " + caseId));

        if (request.getTitle() == null || request.getTitle().isBlank()) {
            throw new IllegalArgumentException("Evidence title is required");
        }

        String evidenceType = (request.getEvidenceType() != null && VALID_EVIDENCE_TYPES.contains(request.getEvidenceType().toUpperCase()))
                ? request.getEvidenceType().toUpperCase() : "LOG_SNIPPET";

        String visibility = "CUSTOMER_VISIBLE".equalsIgnoreCase(request.getVisibility()) ? "CUSTOMER_VISIBLE" : "INTERNAL_ONLY";
        boolean isSensitive = Boolean.TRUE.equals(request.getIsSensitive());

        String evidenceId = "EVID-TECH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        SupportDiagnosticEvidenceEntity evidence = SupportDiagnosticEvidenceEntity.builder()
                .evidenceId(evidenceId)
                .caseId(caseEntity.getCaseId())
                .evidenceType(evidenceType)
                .title(request.getTitle().trim())
                .description(request.getDescription())
                .contentPayload(request.getContentPayload())
                .attachmentId(request.getAttachmentId())
                .visibility(visibility)
                .isSensitive(isSensitive)
                .authorId(authorId != null ? authorId : "system")
                .authorName(authorName != null ? authorName : "System")
                .build();

        SupportDiagnosticEvidenceEntity saved = evidenceRepository.save(evidence);

        logActivity(caseId, "EVIDENCE_ADDED", authorId, authorName, "SUPPORT_ENGINEER",
                null, evidenceType, "Attached evidence [" + evidenceType + "]: " + request.getTitle());

        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EvidenceReferenceDto> getEvidence(String caseId, boolean customerFacingOnly) {
        List<SupportDiagnosticEvidenceEntity> list;
        if (customerFacingOnly) {
            list = evidenceRepository.findByCaseIdAndVisibilityOrderByCreatedAtDesc(caseId, "CUSTOMER_VISIBLE");
        } else {
            list = evidenceRepository.findByCaseIdOrderByCreatedAtDesc(caseId);
        }
        return list.stream().map(this::mapToDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public CaseRelationshipDto addRelationship(String caseId, CreateCaseRelationshipRequest request, String createdBy) {
        SupportDiagnosticCaseEntity source = caseRepository.findByCaseId(caseId)
                .orElseThrow(() -> new NoSuchElementException("Source diagnostic case not found with ID: " + caseId));

        SupportDiagnosticCaseEntity target = resolveCase(request.getTargetCaseId())
                .orElseThrow(() -> new NoSuchElementException("Target diagnostic case not found: " + request.getTargetCaseId()));

        if (source.getCaseId().equals(target.getCaseId())) {
            throw new IllegalArgumentException("Cannot link a diagnostic case to itself");
        }

        String relType = (request.getRelationshipType() != null && VALID_RELATIONSHIP_TYPES.contains(request.getRelationshipType().toUpperCase()))
                ? request.getRelationshipType().toUpperCase() : "RELATED_TO";

        if (relationshipRepository.existsBySourceCaseIdAndTargetCaseIdAndRelationshipType(source.getCaseId(), target.getCaseId(), relType)) {
            throw new IllegalStateException("Relationship of type " + relType + " already exists between these cases");
        }

        // ACYCLIC DEPENDENCY GUARD
        if ("BLOCKED_BY".equals(relType)) {
            if (wouldCreateCycle(source.getCaseId(), target.getCaseId())) {
                throw new IllegalStateException("Cycle detected: Cannot mark case " + source.getCaseReference()
                        + " as BLOCKED_BY " + target.getCaseReference() + " because target is already blocked by source.");
            }
        } else if ("BLOCKS".equals(relType)) {
            if (wouldCreateCycle(target.getCaseId(), source.getCaseId())) {
                throw new IllegalStateException("Cycle detected: Cannot mark case " + source.getCaseReference()
                        + " as BLOCKS " + target.getCaseReference() + " because source is already blocked by target.");
            }
        }

        String relationshipId = "REL-TECH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        SupportDiagnosticCaseRelationshipEntity rel = SupportDiagnosticCaseRelationshipEntity.builder()
                .relationshipId(relationshipId)
                .sourceCaseId(source.getCaseId())
                .targetCaseId(target.getCaseId())
                .relationshipType(relType)
                .notes(request.getNotes())
                .createdBy(createdBy != null ? createdBy : "system")
                .build();

        SupportDiagnosticCaseRelationshipEntity saved = relationshipRepository.save(rel);

        logActivity(source.getCaseId(), "RELATIONSHIP_ADDED", createdBy, createdBy, "SUPPORT_ENGINEER",
                null, relType, "Linked " + relType + " to " + target.getCaseReference());

        return mapToDto(saved, source.getCaseReference(), target.getCaseReference(), target.getTitle(), target.getStatus());
    }

    @Override
    @Transactional
    public void removeRelationship(String relationshipId, String actorId, String actorName) {
        SupportDiagnosticCaseRelationshipEntity rel = relationshipRepository.findByRelationshipId(relationshipId)
                .orElseThrow(() -> new NoSuchElementException("Relationship not found with ID: " + relationshipId));

        relationshipRepository.delete(rel);

        logActivity(rel.getSourceCaseId(), "RELATIONSHIP_REMOVED", actorId, actorName, "SUPPORT_ENGINEER",
                rel.getRelationshipType(), null, "Removed relationship " + rel.getRelationshipType() + " with " + rel.getTargetCaseId());
    }

    @Override
    @Transactional(readOnly = true)
    public List<CaseRelationshipDto> getRelationships(String caseId) {
        SupportDiagnosticCaseEntity currentCase = caseRepository.findByCaseId(caseId)
                .orElseThrow(() -> new NoSuchElementException("Diagnostic case not found with ID: " + caseId));

        List<SupportDiagnosticCaseRelationshipEntity> relationships =
                relationshipRepository.findBySourceCaseIdOrTargetCaseId(caseId, caseId);

        return relationships.stream().map(rel -> {
            boolean isSource = rel.getSourceCaseId().equals(caseId);
            String otherCaseId = isSource ? rel.getTargetCaseId() : rel.getSourceCaseId();
            Optional<SupportDiagnosticCaseEntity> otherOpt = caseRepository.findByCaseId(otherCaseId);

            String otherRef = otherOpt.map(SupportDiagnosticCaseEntity::getCaseReference).orElse(otherCaseId);
            String otherTitle = otherOpt.map(SupportDiagnosticCaseEntity::getTitle).orElse("Unknown Case");
            String otherStatus = otherOpt.map(SupportDiagnosticCaseEntity::getStatus).orElse("UNKNOWN");

            return CaseRelationshipDto.builder()
                    .id(rel.getId())
                    .relationshipId(rel.getRelationshipId())
                    .sourceCaseId(rel.getSourceCaseId())
                    .sourceCaseReference(isSource ? currentCase.getCaseReference() : otherRef)
                    .targetCaseId(rel.getTargetCaseId())
                    .targetCaseReference(isSource ? otherRef : currentCase.getCaseReference())
                    .targetCaseTitle(otherTitle)
                    .targetCaseStatus(otherStatus)
                    .relationshipType(rel.getRelationshipType())
                    .notes(rel.getNotes())
                    .createdBy(rel.getCreatedBy())
                    .createdAt(rel.getCreatedAt())
                    .build();
        }).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public HandoffRecordDto initiateHandoff(String caseId, InitiateHandoffRequest request, String actorId, String actorName) {
        SupportDiagnosticCaseEntity caseEntity = caseRepository.findByCaseId(caseId)
                .orElseThrow(() -> new NoSuchElementException("Diagnostic case not found with ID: " + caseId));

        if (request.getReason() == null || request.getReason().isBlank()) {
            throw new IllegalArgumentException("Handoff reason is required");
        }

        String handoffId = "HANDOFF-TECH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        SupportDiagnosticHandoffEntity handoff = SupportDiagnosticHandoffEntity.builder()
                .handoffId(handoffId)
                .caseId(caseEntity.getCaseId())
                .fromEngineerId(caseEntity.getAssignedEngineerId())
                .fromEngineerName(caseEntity.getAssignedEngineerName())
                .fromTeamId(caseEntity.getOwningTeamId())
                .fromTeamName(caseEntity.getOwningTeamName())
                .toEngineerId(request.getToEngineerId())
                .toEngineerName(request.getToEngineerName())
                .toTeamId(request.getToTeamId())
                .toTeamName(request.getToTeamName())
                .reason(request.getReason().trim())
                .investigationSummary(request.getInvestigationSummary())
                .outstandingQuestions(request.getOutstandingQuestions())
                .status("PENDING")
                .initiatedBy(actorId != null ? actorId : "system")
                .build();

        SupportDiagnosticHandoffEntity saved = handoffRepository.save(handoff);

        caseEntity.setStatus("WAITING_FOR_INTERNAL_HANDOFF");
        caseRepository.save(caseEntity);

        logActivity(caseId, "HANDOFF_INITIATED", actorId, actorName, "SUPPORT_ENGINEER",
                caseEntity.getAssignedEngineerName(), request.getToEngineerName(),
                "Handoff initiated to " + (request.getToEngineerName() != null ? request.getToEngineerName() : request.getToTeamName())
                        + ": " + request.getReason());

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public HandoffRecordDto completeHandoff(String handoffId, CompleteHandoffRequest request, String actorId, String actorName) {
        SupportDiagnosticHandoffEntity handoff = handoffRepository.findByHandoffId(handoffId)
                .orElseThrow(() -> new NoSuchElementException("Handoff record not found with ID: " + handoffId));

        if (!"PENDING".equalsIgnoreCase(handoff.getStatus())) {
            throw new IllegalStateException("Handoff record is not pending: " + handoff.getStatus());
        }

        String action = request.getAction() != null ? request.getAction().toUpperCase() : "";
        SupportDiagnosticCaseEntity caseEntity = caseRepository.findByCaseId(handoff.getCaseId())
                .orElseThrow(() -> new NoSuchElementException("Associated case not found: " + handoff.getCaseId()));

        handoff.setCompletedAt(LocalDateTime.now());
        handoff.setResponseNotes(request.getResponseNotes());

        if ("ACCEPT".equals(action)) {
            handoff.setStatus("ACCEPTED");
            if (handoff.getToEngineerId() != null) {
                caseEntity.setAssignedEngineerId(handoff.getToEngineerId());
                caseEntity.setAssignedEngineerName(handoff.getToEngineerName());
            }
            if (handoff.getToTeamId() != null) {
                caseEntity.setOwningTeamId(handoff.getToTeamId());
                caseEntity.setOwningTeamName(handoff.getToTeamName());
            }
            caseEntity.setStatus("IN_PROGRESS");
            caseRepository.save(caseEntity);

            logActivity(caseEntity.getCaseId(), "HANDOFF_ACCEPTED", actorId, actorName, "SUPPORT_ENGINEER",
                    handoff.getFromEngineerName(), handoff.getToEngineerName(),
                    "Handoff accepted. Case reassigned.");
        } else if ("REJECT".equals(action)) {
            handoff.setStatus("REJECTED");
            caseEntity.setStatus("IN_PROGRESS");
            caseRepository.save(caseEntity);

            logActivity(caseEntity.getCaseId(), "HANDOFF_REJECTED", actorId, actorName, "SUPPORT_ENGINEER",
                    null, null, "Handoff rejected. Notes: " + request.getResponseNotes());
        } else {
            throw new IllegalArgumentException("Action must be either ACCEPT or REJECT");
        }

        SupportDiagnosticHandoffEntity saved = handoffRepository.save(handoff);
        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<HandoffRecordDto> getHandoffs(String caseId) {
        return handoffRepository.findByCaseIdOrderByCreatedAtDesc(caseId).stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public DiagnosticCaseDto resolveCase(String caseId, ResolveDiagnosticCaseRequest request, String resolvedBy) {
        SupportDiagnosticCaseEntity entity = caseRepository.findByCaseId(caseId)
                .orElseThrow(() -> new NoSuchElementException("Diagnostic case not found with ID: " + caseId));

        if (request.getResolutionCauseType() == null || !VALID_RESOLUTION_CAUSE_TYPES.contains(request.getResolutionCauseType().toUpperCase())) {
            throw new IllegalArgumentException("Valid resolutionCauseType is required");
        }

        if (request.getResolutionNotes() == null || request.getResolutionNotes().isBlank()) {
            throw new IllegalArgumentException("Resolution notes are required to resolve a case");
        }

        String prevStatus = entity.getStatus();
        entity.setStatus("RESOLVED");
        entity.setResolutionSummary(request.getResolutionSummary());
        entity.setResolutionCauseType(request.getResolutionCauseType().toUpperCase());
        entity.setResolutionNotes(request.getResolutionNotes().trim());
        entity.setResolvedBy(resolvedBy != null ? resolvedBy : "system");
        entity.setResolvedAt(LocalDateTime.now());

        SupportDiagnosticCaseEntity saved = caseRepository.save(entity);

        // Add resolution note into investigation timeline
        SupportDiagnosticInvestigationEntryEntity resolutionEntry = SupportDiagnosticInvestigationEntryEntity.builder()
                .entryId("ENTRY-TECH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .caseId(caseId)
                .entryType("RESOLUTION_NOTE")
                .summary("Resolved: " + (request.getResolutionSummary() != null ? request.getResolutionSummary() : request.getResolutionCauseType()))
                .details(request.getResolutionNotes())
                .visibility("CUSTOMER_VISIBLE")
                .authorId(resolvedBy != null ? resolvedBy : "system")
                .authorName(resolvedBy != null ? resolvedBy : "System")
                .build();
        entryRepository.save(resolutionEntry);

        logActivity(caseId, "RESOLVED", resolvedBy, resolvedBy, "SUPPORT_ENGINEER",
                prevStatus, "RESOLVED", "Case resolved with cause: " + request.getResolutionCauseType());

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public DiagnosticCaseDto reopenCase(String caseId, ReopenDiagnosticCaseRequest request, String reopenedBy) {
        SupportDiagnosticCaseEntity entity = caseRepository.findByCaseId(caseId)
                .orElseThrow(() -> new NoSuchElementException("Diagnostic case not found with ID: " + caseId));

        if (!"RESOLVED".equalsIgnoreCase(entity.getStatus()) && !"CLOSED".equalsIgnoreCase(entity.getStatus())) {
            throw new IllegalStateException("Only RESOLVED or CLOSED cases can be reopened. Current status: " + entity.getStatus());
        }

        if (request.getReason() == null || request.getReason().isBlank()) {
            throw new IllegalArgumentException("Reopen reason is required");
        }

        String prevStatus = entity.getStatus();
        entity.setStatus("IN_PROGRESS");
        entity.setReopenedBy(reopenedBy != null ? reopenedBy : "system");
        entity.setReopenedAt(LocalDateTime.now());
        entity.setReopenReason(request.getReason().trim());
        entity.setReopenCount(entity.getReopenCount() != null ? entity.getReopenCount() + 1 : 1);

        SupportDiagnosticCaseEntity saved = caseRepository.save(entity);

        logActivity(caseId, "REOPENED", reopenedBy, reopenedBy, "SUPPORT_ENGINEER",
                prevStatus, "IN_PROGRESS", "Case reopened. Reason: " + request.getReason().trim());

        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DiagnosticCaseActivityDto> getActivities(String caseId) {
        return activityRepository.findByCaseIdOrderByCreatedAtDesc(caseId).stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    // =========================================================================
    // Helper Methods
    // =========================================================================

    private boolean wouldCreateCycle(String sourceCaseId, String targetCaseId) {
        Set<String> visited = new HashSet<>();
        Queue<String> queue = new LinkedList<>();
        queue.add(targetCaseId);
        visited.add(targetCaseId);

        while (!queue.isEmpty()) {
            String curr = queue.poll();
            if (curr.equals(sourceCaseId)) {
                return true;
            }
            List<SupportDiagnosticCaseRelationshipEntity> outgoing = relationshipRepository.findBySourceCaseId(curr);
            for (SupportDiagnosticCaseRelationshipEntity rel : outgoing) {
                if ("BLOCKED_BY".equalsIgnoreCase(rel.getRelationshipType())) {
                    if (visited.add(rel.getTargetCaseId())) {
                        queue.add(rel.getTargetCaseId());
                    }
                }
            }
        }
        return false;
    }

    private Optional<SupportDiagnosticCaseEntity> resolveCase(String caseIdOrRef) {
        if (caseIdOrRef == null || caseIdOrRef.isBlank()) {
            return Optional.empty();
        }
        Optional<SupportDiagnosticCaseEntity> byId = caseRepository.findByCaseId(caseIdOrRef.trim());
        if (byId.isPresent()) return byId;
        return caseRepository.findByCaseReference(caseIdOrRef.trim());
    }

    private void validateTransitionAllowed(String current, String target) {
        switch (current) {
            case "OPEN":
                if (!Set.of("TRIAGED", "IN_PROGRESS", "WAITING_FOR_INFORMATION", "WAITING_FOR_INTERNAL_HANDOFF", "CLOSED").contains(target)) {
                    throw new IllegalStateException("Cannot transition from OPEN to " + target);
                }
                break;
            case "TRIAGED":
                if (!Set.of("IN_PROGRESS", "WAITING_FOR_INFORMATION", "WAITING_FOR_INTERNAL_HANDOFF", "RESOLVED", "CLOSED").contains(target)) {
                    throw new IllegalStateException("Cannot transition from TRIAGED to " + target);
                }
                break;
            case "IN_PROGRESS":
                if (!Set.of("WAITING_FOR_INFORMATION", "WAITING_FOR_INTERNAL_HANDOFF", "RESOLVED", "CLOSED").contains(target)) {
                    throw new IllegalStateException("Cannot transition from IN_PROGRESS to " + target);
                }
                break;
            case "WAITING_FOR_INFORMATION":
            case "WAITING_FOR_INTERNAL_HANDOFF":
                if (!Set.of("IN_PROGRESS", "RESOLVED", "CLOSED").contains(target)) {
                    throw new IllegalStateException("Cannot transition from " + current + " to " + target);
                }
                break;
            case "RESOLVED":
                if (!Set.of("CLOSED").contains(target)) {
                    throw new IllegalStateException("From RESOLVED, you can only move to CLOSED or use reopen API.");
                }
                break;
            case "CLOSED":
                throw new IllegalStateException("Closed case cannot transition status directly. Use reopen API.");
            default:
                break;
        }
    }

    private synchronized String generateUniqueCaseReference() {
        int year = Year.now().getValue();
        for (int i = 0; i < 20; i++) {
            int seq = 10000 + (int) (Math.random() * 89999);
            String ref = String.format("TC-%d-%05d", year, seq);
            if (caseRepository.findByCaseReference(ref).isEmpty()) {
                return ref;
            }
        }
        return "TC-" + year + "-" + System.currentTimeMillis() % 100000;
    }

    private void logActivity(String caseId, String type, String actorId, String actorName, String actorRole,
                             String prevValue, String newValue, String details) {
        SupportDiagnosticCaseActivityEntity act = SupportDiagnosticCaseActivityEntity.builder()
                .activityId("ACT-TECH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .caseId(caseId)
                .activityType(type)
                .actorId(actorId != null ? actorId : "system")
                .actorName(actorName != null ? actorName : "System")
                .actorRole(actorRole)
                .previousValue(prevValue)
                .newValue(newValue)
                .details(details)
                .build();
        activityRepository.save(act);
    }

    private DiagnosticCaseDto mapToDto(SupportDiagnosticCaseEntity entity) {
        long noteCount = entryRepository.countByCaseId(entity.getCaseId());
        long evidenceCount = evidenceRepository.countByCaseId(entity.getCaseId());
        long relCount = relationshipRepository.findBySourceCaseId(entity.getCaseId()).size()
                + relationshipRepository.findByTargetCaseId(entity.getCaseId()).size();

        return DiagnosticCaseDto.builder()
                .id(entity.getId())
                .caseId(entity.getCaseId())
                .caseReference(entity.getCaseReference())
                .ticketReference(entity.getTicketReference())
                .title(entity.getTitle())
                .description(entity.getDescription())
                .companyId(entity.getCompanyId())
                .category(entity.getCategory())
                .severity(entity.getSeverity())
                .priority(entity.getPriority())
                .status(entity.getStatus())
                .assignedEngineerId(entity.getAssignedEngineerId())
                .assignedEngineerName(entity.getAssignedEngineerName())
                .owningTeamId(entity.getOwningTeamId())
                .owningTeamName(entity.getOwningTeamName())
                .environment(entity.getEnvironment())
                .affectedFeature(entity.getAffectedFeature())
                .reproductionStatus(entity.getReproductionStatus())
                .dueAt(entity.getDueAt())
                .resolutionSummary(entity.getResolutionSummary())
                .resolutionCauseType(entity.getResolutionCauseType())
                .resolutionNotes(entity.getResolutionNotes())
                .resolvedBy(entity.getResolvedBy())
                .resolvedAt(entity.getResolvedAt())
                .reopenedBy(entity.getReopenedBy())
                .reopenedAt(entity.getReopenedAt())
                .reopenReason(entity.getReopenReason())
                .reopenCount(entity.getReopenCount())
                .createdBy(entity.getCreatedBy())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .version(entity.getVersion())
                .noteCount(noteCount)
                .evidenceCount(evidenceCount)
                .relatedCaseCount(relCount)
                .build();
    }

    private InvestigationEntryDto mapToDto(SupportDiagnosticInvestigationEntryEntity e) {
        return InvestigationEntryDto.builder()
                .id(e.getId())
                .entryId(e.getEntryId())
                .caseId(e.getCaseId())
                .entryType(e.getEntryType())
                .summary(e.getSummary())
                .details(e.getDetails())
                .visibility(e.getVisibility())
                .authorId(e.getAuthorId())
                .authorName(e.getAuthorName())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private EvidenceReferenceDto mapToDto(SupportDiagnosticEvidenceEntity e) {
        return EvidenceReferenceDto.builder()
                .id(e.getId())
                .evidenceId(e.getEvidenceId())
                .caseId(e.getCaseId())
                .evidenceType(e.getEvidenceType())
                .title(e.getTitle())
                .description(e.getDescription())
                .contentPayload(e.getContentPayload())
                .attachmentId(e.getAttachmentId())
                .visibility(e.getVisibility())
                .isSensitive(e.getIsSensitive())
                .authorId(e.getAuthorId())
                .authorName(e.getAuthorName())
                .createdAt(e.getCreatedAt())
                .build();
    }

    private CaseRelationshipDto mapToDto(SupportDiagnosticCaseRelationshipEntity r, String sourceRef, String targetRef, String targetTitle, String targetStatus) {
        return CaseRelationshipDto.builder()
                .id(r.getId())
                .relationshipId(r.getRelationshipId())
                .sourceCaseId(r.getSourceCaseId())
                .sourceCaseReference(sourceRef)
                .targetCaseId(r.getTargetCaseId())
                .targetCaseReference(targetRef)
                .targetCaseTitle(targetTitle)
                .targetCaseStatus(targetStatus)
                .relationshipType(r.getRelationshipType())
                .notes(r.getNotes())
                .createdBy(r.getCreatedBy())
                .createdAt(r.getCreatedAt())
                .build();
    }

    private HandoffRecordDto mapToDto(SupportDiagnosticHandoffEntity h) {
        return HandoffRecordDto.builder()
                .id(h.getId())
                .handoffId(h.getHandoffId())
                .caseId(h.getCaseId())
                .fromEngineerId(h.getFromEngineerId())
                .fromEngineerName(h.getFromEngineerName())
                .fromTeamId(h.getFromTeamId())
                .fromTeamName(h.getFromTeamName())
                .toEngineerId(h.getToEngineerId())
                .toEngineerName(h.getToEngineerName())
                .toTeamId(h.getToTeamId())
                .toTeamName(h.getToTeamName())
                .reason(h.getReason())
                .investigationSummary(h.getInvestigationSummary())
                .outstandingQuestions(h.getOutstandingQuestions())
                .status(h.getStatus())
                .initiatedBy(h.getInitiatedBy())
                .responseNotes(h.getResponseNotes())
                .createdAt(h.getCreatedAt())
                .completedAt(h.getCompletedAt())
                .build();
    }

    private DiagnosticCaseActivityDto mapToDto(SupportDiagnosticCaseActivityEntity a) {
        return DiagnosticCaseActivityDto.builder()
                .id(a.getId())
                .activityId(a.getActivityId())
                .caseId(a.getCaseId())
                .activityType(a.getActivityType())
                .actorId(a.getActorId())
                .actorName(a.getActorName())
                .actorRole(a.getActorRole())
                .previousValue(a.getPreviousValue())
                .newValue(a.getNewValue())
                .details(a.getDetails())
                .createdAt(a.getCreatedAt())
                .build();
    }
}

