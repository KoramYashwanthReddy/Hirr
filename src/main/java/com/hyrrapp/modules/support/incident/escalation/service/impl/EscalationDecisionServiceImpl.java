package com.hyrrapp.modules.support.incident.escalation.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.incident.escalation.dto.EscalationDecisionResponse;
import com.hyrrapp.modules.support.incident.escalation.dto.RecordManagerialDecisionRequest;
import com.hyrrapp.modules.support.incident.escalation.entity.EscalationManagerialDecisionEntity;
import com.hyrrapp.modules.support.incident.escalation.entity.EscalationTimelineEventEntity;
import com.hyrrapp.modules.support.incident.escalation.repository.EscalationManagerialDecisionRepository;
import com.hyrrapp.modules.support.incident.escalation.repository.EscalationTimelineEventRepository;
import com.hyrrapp.modules.support.incident.escalation.service.EscalationDecisionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Year;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class EscalationDecisionServiceImpl implements EscalationDecisionService {

    private final EscalationManagerialDecisionRepository decisionRepository;
    private final EscalationTimelineEventRepository timelineEventRepository;
    private final SupportSecurityEvaluator securityEvaluator;

    @Override
    @Transactional
    public EscalationDecisionResponse recordDecision(RecordManagerialDecisionRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canRecordEscalationDecision(principal)) {
            throw new AccessDeniedException("User is not authorized to record escalation managerial decisions");
        }

        if (req.getRationale() == null || req.getRationale().isBlank()) {
            throw new IllegalArgumentException("Decision rationale is required");
        }

        // If superseding an earlier decision, mark the previous decision as SUPERSEDED
        if (req.getSupersedesDecisionId() != null) {
            decisionRepository.findById(req.getSupersedesDecisionId()).ifPresent(prev -> {
                prev.setDecisionStatus("SUPERSEDED");
                decisionRepository.save(prev);
            });
        }

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        String ref = generateDecisionReference();

        EscalationManagerialDecisionEntity entity = EscalationManagerialDecisionEntity.builder()
                .decisionReference(ref)
                .escalationId(req.getEscalationId())
                .complaintId(req.getComplaintId())
                .decisionType(req.getDecisionType())
                .title(req.getTitle())
                .rationale(req.getRationale())
                .followUpRequirements(req.getFollowUpRequirements())
                .evidenceReferences(req.getEvidenceReferences())
                .decisionStatus("ACTIVE")
                .supersededById(req.getSupersedesDecisionId())
                .decisionMakerId(actorId)
                .decisionMakerName(actorName)
                .decisionMakerRole(actorRole)
                .build();

        EscalationManagerialDecisionEntity saved = decisionRepository.save(entity);

        if (req.getEscalationId() != null) {
            EscalationTimelineEventEntity event = EscalationTimelineEventEntity.builder()
                    .escalationId(req.getEscalationId())
                    .eventType("DECISION_RECORDED")
                    .summary("Managerial decision recorded: " + req.getTitle() + " (" + req.getDecisionType() + ")")
                    .actorId(actorId)
                    .actorName(actorName)
                    .actorRole(actorRole)
                    .build();
            timelineEventRepository.save(event);
        }

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public EscalationDecisionResponse getDecisionById(Long id, UserPrincipal principal) {
        if (!securityEvaluator.canViewEscalations(principal)) {
            throw new AccessDeniedException("User is not authorized to view escalation decisions");
        }
        EscalationManagerialDecisionEntity entity = decisionRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Decision not found with id " + id));
        return mapToResponse(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public EscalationDecisionResponse getDecisionByReference(String reference, UserPrincipal principal) {
        if (!securityEvaluator.canViewEscalations(principal)) {
            throw new AccessDeniedException("User is not authorized to view escalation decisions");
        }
        EscalationManagerialDecisionEntity entity = decisionRepository.findByDecisionReference(reference)
                .orElseThrow(() -> new NoSuchElementException("Decision not found with reference " + reference));
        return mapToResponse(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EscalationDecisionResponse> getDecisionsByEscalationId(Long escalationId, UserPrincipal principal) {
        if (!securityEvaluator.canViewEscalations(principal)) {
            throw new AccessDeniedException("User is not authorized to view escalation decisions");
        }
        return decisionRepository.findByEscalationIdOrderByCreatedAtDesc(escalationId)
                .stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<EscalationDecisionResponse> getDecisionsByComplaintId(Long complaintId, UserPrincipal principal) {
        if (!securityEvaluator.canViewExecutiveComplaints(principal)) {
            throw new AccessDeniedException("User is not authorized to view complaint decisions");
        }
        return decisionRepository.findByComplaintIdOrderByCreatedAtDesc(complaintId)
                .stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private String generateDecisionReference() {
        int year = Year.now().getValue();
        int rand = 1000 + new Random().nextInt(9000);
        return String.format("DEC-%d-%04d", year, rand);
    }

    private EscalationDecisionResponse mapToResponse(EscalationManagerialDecisionEntity d) {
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

