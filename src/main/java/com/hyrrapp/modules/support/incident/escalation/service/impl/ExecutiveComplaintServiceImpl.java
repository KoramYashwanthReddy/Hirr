package com.hyrrapp.modules.support.incident.escalation.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.incident.escalation.dto.*;
import com.hyrrapp.modules.support.incident.escalation.entity.EscalationInternalNoteEntity;
import com.hyrrapp.modules.support.incident.escalation.entity.ExecutiveComplaintEntity;
import com.hyrrapp.modules.support.incident.escalation.repository.EscalationInternalNoteRepository;
import com.hyrrapp.modules.support.incident.escalation.repository.ExecutiveComplaintRepository;
import com.hyrrapp.modules.support.incident.escalation.service.ExecutiveComplaintService;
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
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ExecutiveComplaintServiceImpl implements ExecutiveComplaintService {

    private final ExecutiveComplaintRepository complaintRepository;
    private final EscalationInternalNoteRepository noteRepository;
    private final SupportSecurityEvaluator securityEvaluator;

    @Override
    @Transactional
    public ExecutiveComplaintResponse createComplaint(CreateExecutiveComplaintRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canCreateExecutiveComplaint(principal)) {
            throw new AccessDeniedException("User is not authorized to create executive complaints");
        }

        String ref = generateComplaintReference();
        LocalDateTime received = req.getDateReceived() != null ? req.getDateReceived() : LocalDateTime.now();

        ExecutiveComplaintEntity entity = ExecutiveComplaintEntity.builder()
                .complaintReference(ref)
                .caseId(req.getCaseId())
                .caseReference(req.getCaseReference())
                .escalationId(req.getEscalationId())
                .escalationReference(req.getEscalationReference())
                .companyId(req.getCompanyId())
                .companyName(req.getCompanyName())
                .customerContactName(req.getCustomerContactName())
                .customerContactEmail(req.getCustomerContactEmail())
                .customerContactTitle(req.getCustomerContactTitle())
                .category(req.getCategory() != null ? req.getCategory() : "SERVICE_QUALITY")
                .categoryDetails(req.getCategoryDetails())
                .intakeSource(req.getIntakeSource() != null ? req.getIntakeSource() : "EXECUTIVE_OUTREACH")
                .dateReceived(received)
                .subject(req.getSubject())
                .summary(req.getSummary())
                .detailedDescription(req.getDetailedDescription())
                .requestedOutcome(req.getRequestedOutcome())
                .confidentialityLevel(req.getConfidentialityLevel() != null ? req.getConfidentialityLevel() : "RESTRICTED")
                .status("RECEIVED")
                .assignedManagerId(req.getAssignedManagerId())
                .assignedManagerName(req.getAssignedManagerName())
                .assignedManagerEmail(req.getAssignedManagerEmail())
                .version(0L)
                .build();

        ExecutiveComplaintEntity saved = complaintRepository.save(entity);
        return mapToResponse(saved, principal);
    }

    @Override
    @Transactional(readOnly = true)
    public ExecutiveComplaintResponse getComplaintById(Long id, UserPrincipal principal) {
        if (!securityEvaluator.canViewExecutiveComplaints(principal)) {
            throw new AccessDeniedException("User is not authorized to view executive complaints");
        }
        ExecutiveComplaintEntity entity = findComplaintOrThrow(id);
        return mapToResponse(entity, principal);
    }

    @Override
    @Transactional(readOnly = true)
    public ExecutiveComplaintResponse getComplaintByReference(String reference, UserPrincipal principal) {
        if (!securityEvaluator.canViewExecutiveComplaints(principal)) {
            throw new AccessDeniedException("User is not authorized to view executive complaints");
        }
        ExecutiveComplaintEntity entity = complaintRepository.findByComplaintReference(reference)
                .orElseThrow(() -> new NoSuchElementException("Complaint not found with reference " + reference));
        return mapToResponse(entity, principal);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ExecutiveComplaintResponse> searchComplaints(
            String status, String category, String confidentiality, String query,
            Pageable pageable, UserPrincipal principal) {
        if (!securityEvaluator.canViewExecutiveComplaints(principal)) {
            throw new AccessDeniedException("User is not authorized to view executive complaints");
        }

        Page<ExecutiveComplaintEntity> page = complaintRepository.searchComplaints(
                status, category, confidentiality, query, pageable);

        return page.map(c -> mapToResponse(c, principal));
    }

    @Override
    @Transactional
    public ExecutiveComplaintResponse updateComplaint(Long id, UpdateExecutiveComplaintRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canManageExecutiveComplaint(principal)) {
            throw new AccessDeniedException("User is not authorized to update executive complaints");
        }

        ExecutiveComplaintEntity entity = findComplaintOrThrow(id);

        if (req.getSubject() != null) entity.setSubject(req.getSubject());
        if (req.getSummary() != null) entity.setSummary(req.getSummary());
        if (req.getDetailedDescription() != null) entity.setDetailedDescription(req.getDetailedDescription());
        if (req.getRequestedOutcome() != null) entity.setRequestedOutcome(req.getRequestedOutcome());
        if (req.getConfidentialityLevel() != null) entity.setConfidentialityLevel(req.getConfidentialityLevel());
        if (req.getStatus() != null) entity.setStatus(req.getStatus());
        if (req.getAssignedManagerId() != null) {
            entity.setAssignedManagerId(req.getAssignedManagerId());
            entity.setAssignedManagerName(req.getAssignedManagerName());
            entity.setAssignedManagerEmail(req.getAssignedManagerEmail());
        }

        ExecutiveComplaintEntity saved = complaintRepository.save(entity);
        return mapToResponse(saved, principal);
    }

    @Override
    @Transactional
    public ExecutiveComplaintResponse recordOutcome(Long id, RecordComplaintOutcomeRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canManageExecutiveComplaint(principal)) {
            throw new AccessDeniedException("User is not authorized to record complaint outcomes");
        }

        ExecutiveComplaintEntity entity = findComplaintOrThrow(id);
        String actorId = getActorId(principal);
        String actorName = getActorName(principal);

        entity.setOutcomeType(req.getOutcomeType());
        entity.setOutcomeSummary(req.getOutcomeSummary());
        entity.setResolutionSummary(req.getResolutionSummary());
        entity.setStatus("RESOLVED");
        entity.setResolvedAt(LocalDateTime.now());
        entity.setResolvedById(actorId);
        entity.setResolvedByName(actorName);

        ExecutiveComplaintEntity saved = complaintRepository.save(entity);
        return mapToResponse(saved, principal);
    }

    @Override
    @Transactional
    public EscalationNoteResponse addComplaintNote(Long complaintId, CreateInternalNoteRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canViewExecutiveComplaints(principal)) {
            throw new AccessDeniedException("User is not authorized to add complaint notes");
        }

        ExecutiveComplaintEntity complaint = findComplaintOrThrow(complaintId);
        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        EscalationInternalNoteEntity note = EscalationInternalNoteEntity.builder()
                .complaintId(complaint.getId())
                .escalationId(complaint.getEscalationId())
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
    public List<EscalationNoteResponse> getComplaintNotes(Long complaintId, UserPrincipal principal) {
        if (!securityEvaluator.canViewExecutiveComplaints(principal)) {
            throw new AccessDeniedException("User is not authorized to view complaint notes");
        }

        boolean canSeeConfidential = securityEvaluator.canViewConfidentialComplaintNotes(principal);
        List<EscalationInternalNoteEntity> notes = canSeeConfidential
                ? noteRepository.findByComplaintIdOrderByCreatedAtDesc(complaintId)
                : noteRepository.findByComplaintIdAndIsConfidentialFalseOrderByCreatedAtDesc(complaintId);

        return notes.stream().map(this::mapNoteToResponse).collect(Collectors.toList());
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private ExecutiveComplaintEntity findComplaintOrThrow(Long id) {
        return complaintRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Executive complaint not found with id " + id));
    }

    private String generateComplaintReference() {
        int year = Year.now().getValue();
        int rand = 1000 + new Random().nextInt(9000);
        return String.format("CMP-%d-%04d", year, rand);
    }

    private ExecutiveComplaintResponse mapToResponse(ExecutiveComplaintEntity c, UserPrincipal principal) {
        boolean canSeeConfidential = securityEvaluator.canViewConfidentialComplaintNotes(principal);
        List<EscalationNoteResponse> notes = (canSeeConfidential
                ? noteRepository.findByComplaintIdOrderByCreatedAtDesc(c.getId())
                : noteRepository.findByComplaintIdAndIsConfidentialFalseOrderByCreatedAtDesc(c.getId()))
                .stream().map(this::mapNoteToResponse).collect(Collectors.toList());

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
                .notes(notes)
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

