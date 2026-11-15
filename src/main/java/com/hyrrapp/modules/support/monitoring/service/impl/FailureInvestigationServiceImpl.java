package com.hyrrapp.modules.support.monitoring.service.impl;

import com.hyrrapp.modules.support.monitoring.dto.*;
import com.hyrrapp.modules.support.monitoring.entity.*;
import com.hyrrapp.modules.support.monitoring.repository.*;
import com.hyrrapp.modules.support.monitoring.service.FailureInvestigationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class FailureInvestigationServiceImpl implements FailureInvestigationService {

    private final AutomationInvestigationRepository investigationRepository;
    private final InvestigationNoteRepository noteRepository;
    private final InvestigationAuditEventRepository auditRepository;

    @Override
    @Transactional
    public InvestigationDto createInvestigation(CreateInvestigationRequest request, String performedBy) {
        String investigationId = "INV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        AutomationInvestigationEntity entity = AutomationInvestigationEntity.builder()
                .investigationId(investigationId)
                .sourceModule(request.getSourceModule())
                .sourceRecordId(request.getSourceRecordId())
                .correlationId(request.getCorrelationId())
                .status("OPEN")
                .severity(request.getSeverity() != null ? request.getSeverity() : "MEDIUM")
                .failureCategory(request.getFailureCategory() != null ? request.getFailureCategory() : "UNKNOWN_FAILURE")
                .observedSymptoms(request.getObservedSymptoms())
                .suspectedCause(request.getSuspectedCause())
                .openedBy(performedBy)
                .relatedTicketReference(request.getRelatedTicketReference())
                .relatedIncidentReference(request.getRelatedIncidentReference())
                .tenantId(request.getTenantId())
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        AutomationInvestigationEntity saved = investigationRepository.save(entity);

        recordAudit("CREATE_INVESTIGATION", investigationId, performedBy,
                "Created investigation for " + request.getSourceModule() + " record " + request.getSourceRecordId());

        log.info("Created investigation {} for source {} record {} by {}",
                investigationId, request.getSourceModule(), request.getSourceRecordId(), performedBy);

        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<InvestigationDto> getInvestigationById(String investigationId) {
        return investigationRepository.findById(investigationId).map(this::toDtoWithNotes);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<InvestigationDto> getInvestigations(String status, String failureCategory, Long tenantId, Pageable pageable) {
        if (status != null && !status.isBlank()) {
            return investigationRepository.findByStatusOrderByCreatedAtDesc(status, pageable).map(this::toDto);
        }
        if (failureCategory != null && !failureCategory.isBlank()) {
            return investigationRepository.findByFailureCategoryOrderByCreatedAtDesc(failureCategory, pageable).map(this::toDto);
        }
        if (tenantId != null) {
            return investigationRepository.findByTenantIdOrderByCreatedAtDesc(tenantId, pageable).map(this::toDto);
        }
        return investigationRepository.findAllByOrderByCreatedAtDesc(pageable).map(this::toDto);
    }

    @Override
    @Transactional
    public InvestigationDto updateInvestigation(String investigationId, UpdateInvestigationRequest request, String performedBy) {
        AutomationInvestigationEntity entity = investigationRepository.findById(investigationId)
                .orElseThrow(() -> new IllegalArgumentException("Investigation not found: " + investigationId));

        if ("CLOSED".equalsIgnoreCase(entity.getStatus())) {
            throw new IllegalStateException("Cannot update a closed investigation. Reopen it first.");
        }

        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            validateTransition(entity.getStatus(), request.getStatus());
            entity.setStatus(request.getStatus());
        }
        if (request.getSeverity() != null && !request.getSeverity().isBlank()) {
            entity.setSeverity(request.getSeverity());
        }
        if (request.getFailureCategory() != null && !request.getFailureCategory().isBlank()) {
            entity.setFailureCategory(request.getFailureCategory());
        }
        if (request.getAssignedInvestigator() != null) {
            entity.setAssignedInvestigator(request.getAssignedInvestigator());
        }
        if (request.getSuspectedCause() != null) {
            entity.setSuspectedCause(request.getSuspectedCause());
        }
        if (request.getConfirmedRootCause() != null) {
            entity.setConfirmedRootCause(request.getConfirmedRootCause());
        }
        if (request.getRemediationSummary() != null) {
            entity.setRemediationSummary(request.getRemediationSummary());
        }
        if (request.getRelatedTicketReference() != null) {
            entity.setRelatedTicketReference(request.getRelatedTicketReference());
        }
        if (request.getRelatedIncidentReference() != null) {
            entity.setRelatedIncidentReference(request.getRelatedIncidentReference());
        }
        entity.setUpdatedAt(Instant.now());

        AutomationInvestigationEntity updated = investigationRepository.save(entity);
        recordAudit("UPDATE_INVESTIGATION", investigationId, performedBy, "Updated investigation metadata");

        return toDtoWithNotes(updated);
    }

    @Override
    @Transactional
    public InvestigationNoteDto addNote(String investigationId, AddInvestigationNoteRequest request, String performedBy) {
        AutomationInvestigationEntity investigation = investigationRepository.findById(investigationId)
                .orElseThrow(() -> new IllegalArgumentException("Investigation not found: " + investigationId));

        String noteId = "NOTE-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        InvestigationNoteEntity note = InvestigationNoteEntity.builder()
                .noteId(noteId)
                .investigation(investigation)
                .author(performedBy)
                .noteType(request.getNoteType() != null ? request.getNoteType() : "NOTE")
                .content(request.getContent())
                .createdAt(Instant.now())
                .build();

        InvestigationNoteEntity saved = noteRepository.save(note);
        investigation.setUpdatedAt(Instant.now());
        investigationRepository.save(investigation);

        recordAudit("ADD_NOTE", investigationId, performedBy, "Added note type " + note.getNoteType());

        return InvestigationNoteDto.builder()
                .noteId(saved.getNoteId())
                .author(saved.getAuthor())
                .noteType(saved.getNoteType())
                .content(saved.getContent())
                .createdAt(saved.getCreatedAt())
                .build();
    }

    @Override
    @Transactional
    public InvestigationDto resolveInvestigation(String investigationId, ResolveInvestigationRequest request, String performedBy) {
        AutomationInvestigationEntity entity = investigationRepository.findById(investigationId)
                .orElseThrow(() -> new IllegalArgumentException("Investigation not found: " + investigationId));

        entity.setStatus("RESOLVED");
        entity.setResolutionSummary(request.getResolutionSummary());
        if (request.getConfirmedRootCause() != null && !request.getConfirmedRootCause().isBlank()) {
            entity.setConfirmedRootCause(request.getConfirmedRootCause());
        }
        if (request.getRemediationSummary() != null && !request.getRemediationSummary().isBlank()) {
            entity.setRemediationSummary(request.getRemediationSummary());
        }
        entity.setResolvedBy(performedBy);
        entity.setResolvedAt(Instant.now());
        entity.setUpdatedAt(Instant.now());

        AutomationInvestigationEntity saved = investigationRepository.save(entity);
        recordAudit("RESOLVE_INVESTIGATION", investigationId, performedBy,
                "Resolved investigation: " + request.getResolutionSummary());

        return toDtoWithNotes(saved);
    }

    @Override
    @Transactional
    public InvestigationDto reopenInvestigation(String investigationId, String reason, String performedBy) {
        AutomationInvestigationEntity entity = investigationRepository.findById(investigationId)
                .orElseThrow(() -> new IllegalArgumentException("Investigation not found: " + investigationId));

        entity.setStatus("REOPENED");
        entity.setResolvedAt(null);
        entity.setUpdatedAt(Instant.now());

        AutomationInvestigationEntity saved = investigationRepository.save(entity);

        // Append a note documenting the reopening reason
        addNote(investigationId, AddInvestigationNoteRequest.builder()
                .noteType("STATUS_CHANGE")
                .content("Investigation reopened by " + performedBy + ": " + (reason != null ? reason : "Requires further investigation"))
                .build(), performedBy);

        recordAudit("REOPEN_INVESTIGATION", investigationId, performedBy, "Reopened investigation: " + reason);

        return toDtoWithNotes(saved);
    }

    private void validateTransition(String currentStatus, String targetStatus) {
        if (currentStatus.equalsIgnoreCase(targetStatus)) return;
        // Permitted states: OPEN, INVESTIGATING, MITIGATION_IN_PROGRESS, RESOLVED, CLOSED, REOPENED
        Set<String> validStates = Set.of("OPEN", "INVESTIGATING", "MITIGATION_IN_PROGRESS", "RESOLVED", "CLOSED", "REOPENED");
        if (!validStates.contains(targetStatus.toUpperCase())) {
            throw new IllegalArgumentException("Invalid target investigation status: " + targetStatus);
        }
    }

    private InvestigationDto toDto(AutomationInvestigationEntity e) {
        return InvestigationDto.builder()
                .investigationId(e.getInvestigationId())
                .sourceModule(e.getSourceModule())
                .sourceRecordId(e.getSourceRecordId())
                .correlationId(e.getCorrelationId())
                .status(e.getStatus())
                .severity(e.getSeverity())
                .failureCategory(e.getFailureCategory())
                .observedSymptoms(e.getObservedSymptoms())
                .suspectedCause(e.getSuspectedCause())
                .confirmedRootCause(e.getConfirmedRootCause())
                .remediationSummary(e.getRemediationSummary())
                .resolutionSummary(e.getResolutionSummary())
                .assignedInvestigator(e.getAssignedInvestigator())
                .openedBy(e.getOpenedBy())
                .resolvedBy(e.getResolvedBy())
                .relatedTicketReference(e.getRelatedTicketReference())
                .relatedIncidentReference(e.getRelatedIncidentReference())
                .tenantId(e.getTenantId())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .resolvedAt(e.getResolvedAt())
                .notes(Collections.emptyList())
                .build();
    }

    private InvestigationDto toDtoWithNotes(AutomationInvestigationEntity e) {
        InvestigationDto dto = toDto(e);
        List<InvestigationNoteDto> notes = noteRepository
                .findByInvestigationInvestigationIdOrderByCreatedAtAsc(e.getInvestigationId())
                .stream()
                .map(n -> InvestigationNoteDto.builder()
                        .noteId(n.getNoteId())
                        .author(n.getAuthor())
                        .noteType(n.getNoteType())
                        .content(n.getContent())
                        .createdAt(n.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
        dto.setNotes(notes);
        return dto;
    }

    private void recordAudit(String action, String investigationId, String performedBy, String details) {
        InvestigationAuditEventEntity audit = InvestigationAuditEventEntity.builder()
                .auditId("AUD-INV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .investigationId(investigationId)
                .action(action)
                .performedBy(performedBy != null ? performedBy : "system")
                .details(details)
                .createdAt(Instant.now())
                .build();
        auditRepository.save(audit);
    }
}

