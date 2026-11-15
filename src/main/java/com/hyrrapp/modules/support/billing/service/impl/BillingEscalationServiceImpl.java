package com.hyrrapp.modules.support.billing.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.BillingEscalationResponse;
import com.hyrrapp.modules.support.billing.dto.CreateBillingEscalationRequest;
import com.hyrrapp.modules.support.billing.dto.ResolveBillingEscalationRequest;
import com.hyrrapp.modules.support.billing.entity.SupportBillingCaseEntity;
import com.hyrrapp.modules.support.billing.entity.SupportBillingCaseEventEntity;
import com.hyrrapp.modules.support.billing.entity.SupportBillingEscalationEntity;
import com.hyrrapp.modules.support.billing.repository.SupportBillingCaseEventRepository;
import com.hyrrapp.modules.support.billing.repository.SupportBillingCaseRepository;
import com.hyrrapp.modules.support.billing.repository.SupportBillingEscalationRepository;
import com.hyrrapp.modules.support.billing.sanitizer.BillingSecretSanitizer;
import com.hyrrapp.modules.support.billing.service.BillingEscalationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.Year;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class BillingEscalationServiceImpl implements BillingEscalationService {

    private final SupportBillingEscalationRepository escalationRepository;
    private final SupportBillingCaseRepository caseRepository;
    private final SupportBillingCaseEventRepository eventRepository;
    private final BillingSecretSanitizer sanitizer;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public BillingEscalationResponse escalateCase(Long caseId, CreateBillingEscalationRequest request, UserPrincipal principal) {
        checkAuditorMutation(principal);

        SupportBillingCaseEntity caseEntity = caseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Billing case not found with id: " + caseId));

        int currentYear = Year.now().getValue();
        long count = escalationRepository.count() + 1;
        String escRef = String.format("BESC-%d-%04d", currentYear, count);

        String sanitizedReason = sanitizer.sanitize(request.getReason());
        String sanitizedBlocker = sanitizer.sanitize(request.getBlockerDetails());
        String sanitizedEvidence = sanitizer.sanitize(request.getEvidenceReferences());

        SupportBillingEscalationEntity entity = SupportBillingEscalationEntity.builder()
                .escalationReference(escRef)
                .caseId(caseId)
                .escalationType(request.getEscalationType().toUpperCase())
                .targetTeam(request.getTargetTeam().toUpperCase())
                .reason(sanitizedReason)
                .blockerDetails(sanitizedBlocker)
                .evidenceReferences(sanitizedEvidence)
                .escalationStatus("PENDING")
                .escalatedById(principal != null ? String.valueOf(principal.getId()) : "SYSTEM")
                .escalatedByName(principal != null ? principal.getUsername() : "System")
                .build();

        SupportBillingEscalationEntity saved = escalationRepository.save(entity);

        // Update case status to ESCALATED
        caseEntity.setStatus("ESCALATED");
        caseEntity.setEscalationReason(sanitizedReason);
        caseEntity.setEscalatedToTeam(saved.getTargetTeam());
        caseEntity.setEscalatedAt(LocalDateTime.now());
        caseEntity.setLastActivityAt(LocalDateTime.now());
        caseRepository.save(caseEntity);

        recordEvent(caseId, "ESCALATED", "Case escalated to " + saved.getTargetTeam() + ": " + escRef,
                principal, Map.of("reference", escRef, "targetTeam", saved.getTargetTeam(), "type", saved.getEscalationType()));

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public BillingEscalationResponse resolveEscalation(Long escalationId, ResolveBillingEscalationRequest request, UserPrincipal principal) {
        checkAuditorMutation(principal);

        SupportBillingEscalationEntity entity = escalationRepository.findById(escalationId)
                .orElseThrow(() -> new ResourceNotFoundException("Escalation not found with id: " + escalationId));

        String sanitizedNotes = sanitizer.sanitize(request.getResolutionNotes());
        entity.setEscalationStatus(request.getStatus().toUpperCase());
        entity.setResolutionNotes(sanitizedNotes);
        entity.setHandledById(principal != null ? String.valueOf(principal.getId()) : "SYSTEM");
        entity.setHandledByName(principal != null ? principal.getUsername() : "System");
        entity.setResolvedAt(LocalDateTime.now());

        SupportBillingEscalationEntity saved = escalationRepository.save(entity);

        recordEvent(entity.getCaseId(), "ESCALATION_RESOLVED", "Escalation " + saved.getEscalationReference() + " marked as " + saved.getEscalationStatus(),
                principal, Map.of("reference", saved.getEscalationReference(), "status", saved.getEscalationStatus()));

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BillingEscalationResponse> getEscalationsByCase(Long caseId) {
        return escalationRepository.findByCaseIdOrderByCreatedAtDesc(caseId).stream()
                .map(this::mapToResponse)
                .toList();
    }

    private void checkAuditorMutation(UserPrincipal principal) {
        if (principal != null && principal.getAuthorities() != null) {
            boolean hasAuditor = principal.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_SUPPORT_AUDITOR") ||
                                   a.getAuthority().equals("ROLE_SUPPORT_QUALITY_AUDITOR"));
            boolean hasPrivileged = principal.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_SUPPORT_ADMIN") ||
                                   a.getAuthority().equals("ROLE_ADMIN") ||
                                   a.getAuthority().equals("ROLE_SUPER_ADMIN") ||
                                   a.getAuthority().equals("ROLE_SUPPORT_MANAGER"));
            if (hasAuditor && !hasPrivileged) {
                log.warn("Auditor Zero-Mutation Guard: Auditor attempted mutation in BillingEscalationService");
                throw new AccessDeniedException("Auditor Zero-Mutation Guard: Read-only access enforced for auditor roles");
            }
        }
    }

    private void recordEvent(Long caseId, String eventType, String description, UserPrincipal principal, Map<String, Object> meta) {
        String metaJson = null;
        if (meta != null) {
            try {
                metaJson = objectMapper.writeValueAsString(meta);
            } catch (Exception ignored) {}
        }

        SupportBillingCaseEventEntity event = SupportBillingCaseEventEntity.builder()
                .caseId(caseId)
                .eventType(eventType)
                .description(description)
                .actorId(principal != null ? String.valueOf(principal.getId()) : "SYSTEM")
                .actorName(principal != null ? principal.getUsername() : "System")
                .metadataJson(metaJson)
                .build();

        eventRepository.save(event);
    }

    private BillingEscalationResponse mapToResponse(SupportBillingEscalationEntity entity) {
        return BillingEscalationResponse.builder()
                .id(entity.getId())
                .escalationReference(entity.getEscalationReference())
                .caseId(entity.getCaseId())
                .escalationType(entity.getEscalationType())
                .targetTeam(entity.getTargetTeam())
                .reason(entity.getReason())
                .blockerDetails(entity.getBlockerDetails())
                .evidenceReferences(entity.getEvidenceReferences())
                .escalationStatus(entity.getEscalationStatus())
                .resolutionNotes(entity.getResolutionNotes())
                .escalatedById(entity.getEscalatedById())
                .escalatedByName(entity.getEscalatedByName())
                .handledById(entity.getHandledById())
                .handledByName(entity.getHandledByName())
                .createdAt(entity.getCreatedAt())
                .resolvedAt(entity.getResolvedAt())
                .build();
    }
}

