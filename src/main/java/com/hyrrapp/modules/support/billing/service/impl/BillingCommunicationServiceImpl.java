package com.hyrrapp.modules.support.billing.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.*;
import com.hyrrapp.modules.support.billing.entity.*;
import com.hyrrapp.modules.support.billing.repository.*;
import com.hyrrapp.modules.support.billing.sanitizer.BillingSecretSanitizer;
import com.hyrrapp.modules.support.billing.service.BillingCommunicationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class BillingCommunicationServiceImpl implements BillingCommunicationService {

    private final SupportBillingInternalNoteRepository noteRepository;
    private final SupportBillingCommunicationRepository communicationRepository;
    private final SupportBillingCaseRepository caseRepository;
    private final SupportBillingCaseEventRepository eventRepository;
    private final BillingSecretSanitizer sanitizer;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public BillingNoteResponse addInternalNote(Long caseId, CreateBillingNoteRequest request, UserPrincipal principal) {
        checkAuditorMutation(principal);

        SupportBillingCaseEntity caseEntity = caseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Billing case not found with id: " + caseId));

        String sanitizedText = sanitizer.sanitize(request.getNoteText());

        SupportBillingInternalNoteEntity entity = SupportBillingInternalNoteEntity.builder()
                .caseId(caseId)
                .authorId(principal != null ? String.valueOf(principal.getId()) : "SYSTEM")
                .authorName(principal != null ? principal.getUsername() : "System")
                .authorRole(principal != null && principal.getAuthorities() != null && !principal.getAuthorities().isEmpty() ?
                        principal.getAuthorities().iterator().next().getAuthority() : "BILLING_SUPPORT_SPECIALIST")
                .noteText(sanitizedText)
                .isConfidential(request.getIsConfidential() == null || request.getIsConfidential())
                .build();

        SupportBillingInternalNoteEntity saved = noteRepository.save(entity);

        caseEntity.setLastActivityAt(LocalDateTime.now());
        caseRepository.save(caseEntity);

        recordEvent(caseId, "NOTE_ADDED", "Internal note added by " + saved.getAuthorName(),
                principal, Map.of("authorId", saved.getAuthorId(), "role", saved.getAuthorRole()));

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BillingNoteResponse> getInternalNotes(Long caseId) {
        return noteRepository.findByCaseIdOrderByCreatedAtDesc(caseId).stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    @Transactional
    public BillingCommunicationResponse sendCommunication(Long caseId, CreateBillingCommunicationRequest request, UserPrincipal principal) {
        checkAuditorMutation(principal);

        SupportBillingCaseEntity caseEntity = caseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Billing case not found with id: " + caseId));

        String sanitizedText = sanitizer.sanitize(request.getMessageText());

        SupportBillingCommunicationEntity entity = SupportBillingCommunicationEntity.builder()
                .caseId(caseId)
                .senderType("AGENT")
                .senderId(principal != null ? String.valueOf(principal.getId()) : "SYSTEM")
                .senderName(principal != null ? principal.getUsername() : "Support Agent")
                .messageText(sanitizedText)
                .isVisibleToCustomer(request.getIsVisibleToCustomer() == null || request.getIsVisibleToCustomer())
                .build();

        SupportBillingCommunicationEntity saved = communicationRepository.save(entity);

        // Transition status to AWAITING_CUSTOMER if currently INVESTIGATING or ASSIGNED
        if ("INVESTIGATING".equals(caseEntity.getStatus()) || "ASSIGNED".equals(caseEntity.getStatus())) {
            caseEntity.setStatus("AWAITING_CUSTOMER");
        }
        caseEntity.setLastActivityAt(LocalDateTime.now());
        caseRepository.save(caseEntity);

        recordEvent(caseId, "COMMUNICATION_SENT", "Customer communication sent by " + saved.getSenderName(),
                principal, Map.of("senderId", saved.getSenderId()));

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BillingCommunicationResponse> getCommunications(Long caseId, boolean customerVisibleOnly) {
        List<SupportBillingCommunicationEntity> list = customerVisibleOnly ?
                communicationRepository.findByCaseIdAndIsVisibleToCustomerTrueOrderByCreatedAtAsc(caseId) :
                communicationRepository.findByCaseIdOrderByCreatedAtAsc(caseId);

        return list.stream().map(this::mapToResponse).toList();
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
                log.warn("Auditor Zero-Mutation Guard: Auditor attempted mutation in BillingCommunicationService");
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

    private BillingNoteResponse mapToResponse(SupportBillingInternalNoteEntity entity) {
        return BillingNoteResponse.builder()
                .id(entity.getId())
                .caseId(entity.getCaseId())
                .authorId(entity.getAuthorId())
                .authorName(entity.getAuthorName())
                .authorRole(entity.getAuthorRole())
                .noteText(entity.getNoteText())
                .isConfidential(entity.getIsConfidential())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private BillingCommunicationResponse mapToResponse(SupportBillingCommunicationEntity entity) {
        return BillingCommunicationResponse.builder()
                .id(entity.getId())
                .caseId(entity.getCaseId())
                .senderType(entity.getSenderType())
                .senderId(entity.getSenderId())
                .senderName(entity.getSenderName())
                .messageText(entity.getMessageText())
                .isVisibleToCustomer(entity.getIsVisibleToCustomer())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

