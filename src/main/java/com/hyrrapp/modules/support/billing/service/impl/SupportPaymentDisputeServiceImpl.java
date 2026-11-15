package com.hyrrapp.modules.support.billing.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.*;
import com.hyrrapp.modules.support.billing.entity.SupportPaymentDisputeEntity;
import com.hyrrapp.modules.support.billing.entity.SupportRefundDisputeEvidenceEntity;
import com.hyrrapp.modules.support.billing.entity.SupportRefundDisputeNoteEntity;
import com.hyrrapp.modules.support.billing.repository.SupportPaymentDisputeRepository;
import com.hyrrapp.modules.support.billing.repository.SupportRefundDisputeEvidenceRepository;
import com.hyrrapp.modules.support.billing.repository.SupportRefundDisputeNoteRepository;
import com.hyrrapp.modules.support.billing.sanitizer.BillingSecretSanitizer;
import com.hyrrapp.modules.support.billing.service.SupportPaymentDisputeService;
import com.hyrrapp.modules.support.billing.service.SupportRefundAuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class SupportPaymentDisputeServiceImpl implements SupportPaymentDisputeService {

    private final SupportPaymentDisputeRepository disputeRepository;
    private final SupportRefundDisputeEvidenceRepository evidenceRepository;
    private final SupportRefundDisputeNoteRepository noteRepository;
    private final SupportRefundAuditService auditService;
    private final BillingSecretSanitizer sanitizer;

    @Override
    @Transactional
    public PaymentDisputeResponse createDispute(CreatePaymentDisputeRequest request, UserPrincipal principal) {
        log.info("Creating dispute for transactionId={}, amount={}",
                request.getTransactionId(), request.getDisputedAmount());

        String reference = String.format("PDISP-%d-%04d", LocalDate.now().getYear(),
                (int) (Math.random() * 9000) + 1000);

        String actorId = principal != null ? String.valueOf(principal.getId()) : "101";
        String actorName = principal != null ? principal.getUsername() : "Support Agent";

        SupportPaymentDisputeEntity entity = SupportPaymentDisputeEntity.builder()
                .disputeReference(reference)
                .transactionId(request.getTransactionId())
                .billingCaseId(request.getBillingCaseId())
                .refundRequestId(request.getRefundRequestId())
                .category(request.getCategory())
                .status("OPEN")
                .priority(request.getPriority() != null ? request.getPriority() : "MEDIUM")
                .customerStatement(sanitizer.sanitize(request.getCustomerStatement()))
                .disputedAmount(request.getDisputedAmount())
                .currency(request.getCurrency() != null ? request.getCurrency() : "USD")
                .assignedInvestigatorId(actorId)
                .assignedInvestigatorName(actorName)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        SupportPaymentDisputeEntity saved = disputeRepository.save(entity);

        auditService.logRefundEvent(request.getRefundRequestId(), saved.getId(), "DISPUTE_CREATED",
                null, "OPEN", actorId, actorName,
                "Created payment dispute " + saved.getDisputeReference() + " for " +
                        saved.getDisputedAmount() + " " + saved.getCurrency(),
                null);

        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentDisputeResponse getDisputeById(Long id, UserPrincipal principal) {
        SupportPaymentDisputeEntity entity = disputeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Dispute not found with ID: " + id));
        return toDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentDisputeResponse getDisputeByReference(String reference, UserPrincipal principal) {
        SupportPaymentDisputeEntity entity = disputeRepository.findByDisputeReference(reference)
                .orElseThrow(() -> new IllegalArgumentException("Dispute not found with reference: " + reference));
        return toDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PaymentDisputeResponse> searchDisputes(
            String status, String category, String priority, Long transactionId,
            String query, Pageable pageable, UserPrincipal principal) {
        return disputeRepository.searchDisputes(status, category, priority, transactionId, query, pageable)
                .map(this::toDto);
    }

    @Override
    @Transactional
    public PaymentDisputeResponse updateDispute(Long id, UpdatePaymentDisputeRequest request, UserPrincipal principal) {
        SupportPaymentDisputeEntity entity = disputeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Dispute not found with ID: " + id));

        String fromStatus = entity.getStatus();
        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            entity.setStatus(request.getStatus().trim());
        }
        if (request.getPriority() != null && !request.getPriority().isBlank()) {
            entity.setPriority(request.getPriority().trim());
        }
        if (request.getAssignedInvestigatorId() != null) {
            entity.setAssignedInvestigatorId(request.getAssignedInvestigatorId());
            entity.setAssignedInvestigatorName(request.getAssignedInvestigatorName());
        }
        if (request.getFindingsSummary() != null) {
            entity.setFindingsSummary(sanitizer.sanitize(request.getFindingsSummary()));
        }
        entity.setUpdatedAt(LocalDateTime.now());
        SupportPaymentDisputeEntity saved = disputeRepository.save(entity);

        String actorId = principal != null ? String.valueOf(principal.getId()) : "101";
        String actorName = principal != null ? principal.getUsername() : "Support Agent";

        if (!fromStatus.equals(saved.getStatus())) {
            auditService.logRefundEvent(saved.getRefundRequestId(), saved.getId(), "DISPUTE_STATUS_CHANGED",
                    fromStatus, saved.getStatus(), actorId, actorName,
                    "Dispute status updated from " + fromStatus + " to " + saved.getStatus(),
                    null);
        }

        return toDto(saved);
    }

    @Override
    @Transactional
    public PaymentDisputeResponse resolveDispute(Long id, ResolvePaymentDisputeRequest request, UserPrincipal principal) {
        SupportPaymentDisputeEntity entity = disputeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Dispute not found with ID: " + id));

        if ("RESOLVED".equalsIgnoreCase(entity.getStatus()) || "CLOSED".equalsIgnoreCase(entity.getStatus())) {
            throw new IllegalStateException("Dispute is already resolved or closed.");
        }

        String fromStatus = entity.getStatus();
        String actorId = principal != null ? String.valueOf(principal.getId()) : "101";
        String actorName = principal != null ? principal.getUsername() : "Support Agent";

        entity.setStatus("RESOLVED");
        entity.setResolutionOutcome(request.getResolutionOutcome());
        entity.setResolutionSummary(sanitizer.sanitize(request.getResolutionSummary()));
        entity.setResolvedBy(actorName);
        entity.setResolvedAt(LocalDateTime.now());
        entity.setUpdatedAt(LocalDateTime.now());

        SupportPaymentDisputeEntity saved = disputeRepository.save(entity);

        auditService.logRefundEvent(saved.getRefundRequestId(), saved.getId(), "DISPUTE_RESOLVED",
                fromStatus, "RESOLVED", actorId, actorName,
                "Dispute resolved with outcome " + request.getResolutionOutcome() + ": " + request.getResolutionSummary(),
                null);

        return toDto(saved);
    }

    @Override
    @Transactional
    public RefundDisputeEvidenceDto addEvidence(Long disputeId, RefundDisputeEvidenceDto evidenceDto, UserPrincipal principal) {
        SupportPaymentDisputeEntity dispute = disputeRepository.findById(disputeId)
                .orElseThrow(() -> new IllegalArgumentException("Dispute not found with ID: " + disputeId));

        String actorId = principal != null ? String.valueOf(principal.getId()) : "101";
        String actorName = principal != null ? principal.getUsername() : "Support Agent";

        SupportRefundDisputeEvidenceEntity entity = SupportRefundDisputeEvidenceEntity.builder()
                .disputeId(dispute.getId())
                .refundRequestId(dispute.getRefundRequestId())
                .evidenceType(evidenceDto.getEvidenceType() != null ? evidenceDto.getEvidenceType() : "CUSTOMER_COMMUNICATION")
                .fileName(evidenceDto.getFileName())
                .fileSizeBytes(evidenceDto.getFileSizeBytes() != null ? evidenceDto.getFileSizeBytes() : 1024L)
                .contentType(evidenceDto.getContentType() != null ? evidenceDto.getContentType() : "application/pdf")
                .storagePath(evidenceDto.getStoragePath() != null ? evidenceDto.getStoragePath() : "/evidence/" + evidenceDto.getFileName())
                .sanitizedDescription(sanitizer.sanitize(evidenceDto.getSanitizedDescription()))
                .uploadedById(actorId)
                .uploadedByName(actorName)
                .uploadedAt(LocalDateTime.now())
                .build();

        SupportRefundDisputeEvidenceEntity saved = evidenceRepository.save(entity);

        auditService.logRefundEvent(dispute.getRefundRequestId(), dispute.getId(), "DISPUTE_EVIDENCE_ATTACHED",
                null, null, actorId, actorName,
                "Attached evidence " + saved.getFileName() + " (" + saved.getEvidenceType() + ")",
                null);

        return toEvidenceDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RefundDisputeEvidenceDto> getDisputeEvidence(Long disputeId, UserPrincipal principal) {
        return evidenceRepository.findByDisputeIdOrderByUploadedAtDesc(disputeId)
                .stream()
                .map(this::toEvidenceDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public RefundDisputeNoteDto addNote(Long disputeId, CreateRefundDisputeNoteRequest noteRequest, UserPrincipal principal) {
        SupportPaymentDisputeEntity dispute = disputeRepository.findById(disputeId)
                .orElseThrow(() -> new IllegalArgumentException("Dispute not found with ID: " + disputeId));

        String actorId = principal != null ? String.valueOf(principal.getId()) : "101";
        String actorName = principal != null ? principal.getUsername() : "Support Agent";
        String actorRole = principal != null && principal.getAuthorities() != null && !principal.getAuthorities().isEmpty()
                ? principal.getAuthorities().iterator().next().getAuthority()
                : "ROLE_SUPPORT_AGENT";

        SupportRefundDisputeNoteEntity note = SupportRefundDisputeNoteEntity.builder()
                .disputeId(dispute.getId())
                .refundRequestId(dispute.getRefundRequestId())
                .authorId(actorId)
                .authorName(actorName)
                .authorRole(actorRole)
                .noteType(noteRequest.getNoteType() != null ? noteRequest.getNoteType() : "INVESTIGATION")
                .content(sanitizer.sanitize(noteRequest.getContent()))
                .customerVisible(Boolean.TRUE.equals(noteRequest.getCustomerVisible()))
                .createdAt(LocalDateTime.now())
                .build();

        SupportRefundDisputeNoteEntity saved = noteRepository.save(note);
        return toNoteDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RefundDisputeNoteDto> getDisputeNotes(Long disputeId, UserPrincipal principal) {
        return noteRepository.findByDisputeIdOrderByCreatedAtAsc(disputeId)
                .stream()
                .map(this::toNoteDto)
                .collect(Collectors.toList());
    }

    private PaymentDisputeResponse toDto(SupportPaymentDisputeEntity entity) {
        return PaymentDisputeResponse.builder()
                .id(entity.getId())
                .disputeReference(entity.getDisputeReference())
                .transactionId(entity.getTransactionId())
                .billingCaseId(entity.getBillingCaseId())
                .refundRequestId(entity.getRefundRequestId())
                .category(entity.getCategory())
                .status(entity.getStatus())
                .priority(entity.getPriority())
                .customerStatement(entity.getCustomerStatement())
                .disputedAmount(entity.getDisputedAmount())
                .currency(entity.getCurrency())
                .assignedInvestigatorId(entity.getAssignedInvestigatorId())
                .assignedInvestigatorName(entity.getAssignedInvestigatorName())
                .findingsSummary(entity.getFindingsSummary())
                .resolutionOutcome(entity.getResolutionOutcome())
                .resolutionSummary(entity.getResolutionSummary())
                .resolvedBy(entity.getResolvedBy())
                .resolvedAt(entity.getResolvedAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private RefundDisputeEvidenceDto toEvidenceDto(SupportRefundDisputeEvidenceEntity entity) {
        return RefundDisputeEvidenceDto.builder()
                .id(entity.getId())
                .disputeId(entity.getDisputeId())
                .refundRequestId(entity.getRefundRequestId())
                .evidenceType(entity.getEvidenceType())
                .fileName(entity.getFileName())
                .fileSizeBytes(entity.getFileSizeBytes())
                .contentType(entity.getContentType())
                .storagePath(entity.getStoragePath())
                .sanitizedDescription(entity.getSanitizedDescription())
                .uploadedById(entity.getUploadedById())
                .uploadedByName(entity.getUploadedByName())
                .uploadedAt(entity.getUploadedAt())
                .build();
    }

    private RefundDisputeNoteDto toNoteDto(SupportRefundDisputeNoteEntity entity) {
        return RefundDisputeNoteDto.builder()
                .id(entity.getId())
                .disputeId(entity.getDisputeId())
                .refundRequestId(entity.getRefundRequestId())
                .authorId(entity.getAuthorId())
                .authorName(entity.getAuthorName())
                .authorRole(entity.getAuthorRole())
                .noteType(entity.getNoteType())
                .content(entity.getContent())
                .customerVisible(entity.getCustomerVisible())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
