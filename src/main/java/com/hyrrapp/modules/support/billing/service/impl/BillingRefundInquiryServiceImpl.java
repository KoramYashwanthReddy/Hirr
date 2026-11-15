package com.hyrrapp.modules.support.billing.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.PaymentTransactionEntity;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.support.billing.dto.CreateRefundInquiryRequest;
import com.hyrrapp.modules.support.billing.dto.RefundInquiryResponse;
import com.hyrrapp.modules.support.billing.dto.ReviewRefundInquiryRequest;
import com.hyrrapp.modules.support.billing.entity.SupportBillingCaseEntity;
import com.hyrrapp.modules.support.billing.entity.SupportBillingCaseEventEntity;
import com.hyrrapp.modules.support.billing.entity.SupportBillingRefundInquiryEntity;
import com.hyrrapp.modules.support.billing.repository.SupportBillingCaseEventRepository;
import com.hyrrapp.modules.support.billing.repository.SupportBillingCaseRepository;
import com.hyrrapp.modules.support.billing.repository.SupportBillingRefundInquiryRepository;
import com.hyrrapp.modules.support.billing.sanitizer.BillingSecretSanitizer;
import com.hyrrapp.modules.support.billing.service.BillingRefundInquiryService;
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
public class BillingRefundInquiryServiceImpl implements BillingRefundInquiryService {

    private final SupportBillingRefundInquiryRepository refundInquiryRepository;
    private final SupportBillingCaseRepository caseRepository;
    private final SupportBillingCaseEventRepository eventRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final BillingSecretSanitizer sanitizer;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public RefundInquiryResponse createRefundInquiry(Long caseId, CreateRefundInquiryRequest request, UserPrincipal principal) {
        checkAuditorMutation(principal);

        SupportBillingCaseEntity caseEntity = caseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Billing case not found with id: " + caseId));

        if (request.getRequestedAmount() == null || request.getRequestedAmount().signum() <= 0) {
            throw new BadRequestException("Requested amount must be strictly greater than zero");
        }

        // Validate transaction if provided
        Long txId = request.getTransactionId();
        String txNo = request.getTransactionNo();
        if (txId != null) {
            Optional<PaymentTransactionEntity> txOpt = paymentTransactionRepository.findById(txId);
            if (txOpt.isPresent()) {
                PaymentTransactionEntity tx = txOpt.get();
                txNo = tx.getTransactionNo();
                if (tx.getAmount() != null && request.getRequestedAmount().compareTo(tx.getAmount()) > 0) {
                    throw new BadRequestException("Requested refund amount cannot exceed transaction amount (" + tx.getAmount() + ")");
                }
            }
        }

        int currentYear = Year.now().getValue();
        long count = refundInquiryRepository.count() + 1;
        String inqRef = String.format("BRFINQ-%d-%04d", currentYear, count);

        String sanitizedReason = sanitizer.sanitize(request.getRefundReason());
        String sanitizedJustification = sanitizer.sanitize(request.getCustomerJustification());
        String sanitizedNotes = sanitizer.sanitize(request.getEligibilityNotes());

        SupportBillingRefundInquiryEntity entity = SupportBillingRefundInquiryEntity.builder()
                .inquiryReference(inqRef)
                .caseId(caseId)
                .transactionId(txId)
                .transactionNo(txNo)
                .requestedAmount(request.getRequestedAmount())
                .currency(request.getCurrency() != null ? request.getCurrency().toUpperCase() : "USD")
                .refundReason(sanitizedReason)
                .customerJustification(sanitizedJustification)
                .inquiryStatus("SUBMITTED")
                .eligibilityCheckPassed(Boolean.TRUE.equals(request.getEligibilityCheckPassed()))
                .eligibilityNotes(sanitizedNotes)
                .createdById(principal != null ? String.valueOf(principal.getId()) : "SYSTEM")
                .createdByName(principal != null ? principal.getUsername() : "System")
                .build();

        SupportBillingRefundInquiryEntity saved = refundInquiryRepository.save(entity);

        recordEvent(caseId, "REFUND_INQUIRY_CREATED", "Refund inquiry submitted: " + inqRef + " for " + saved.getRequestedAmount() + " " + saved.getCurrency(),
                principal, Map.of("reference", inqRef, "amount", saved.getRequestedAmount()));

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public RefundInquiryResponse reviewRefundInquiry(Long inquiryId, ReviewRefundInquiryRequest request, UserPrincipal principal) {
        checkAuditorMutation(principal);

        SupportBillingRefundInquiryEntity entity = refundInquiryRepository.findById(inquiryId)
                .orElseThrow(() -> new ResourceNotFoundException("Refund inquiry not found with id: " + inquiryId));

        String action = request.getReviewAction().toUpperCase();
        String notes = sanitizer.sanitize(request.getNotes());

        switch (action) {
            case "ESCALATE_TO_FINANCE" -> {
                entity.setInquiryStatus("ESCALATED_TO_FINANCE");
                entity.setFinancialEscalationReference(request.getEscalationReference() != null ?
                        request.getEscalationReference() : "FIN-ESC-" + entity.getInquiryReference());
                // Update parent case to AWAITING_FINANCIAL_ACTION
                SupportBillingCaseEntity caseEntity = caseRepository.findById(entity.getCaseId()).orElse(null);
                if (caseEntity != null) {
                    caseEntity.setStatus("AWAITING_FINANCIAL_ACTION");
                    caseEntity.setLastActivityAt(LocalDateTime.now());
                    caseRepository.save(caseEntity);
                }
            }
            case "APPROVE_BY_FINANCE" -> {
                entity.setInquiryStatus("APPROVED_BY_FINANCE");
                entity.setFinancialApproverId(principal != null ? String.valueOf(principal.getId()) : "FINANCE_LEAD");
                entity.setFinancialApproverName(principal != null ? principal.getUsername() : "Finance Lead");
            }
            case "REJECT" -> {
                entity.setInquiryStatus("REJECTED");
            }
            default -> throw new BadRequestException("Unsupported refund inquiry review action: " + action);
        }

        if (notes != null) {
            entity.setEligibilityNotes((entity.getEligibilityNotes() != null ? entity.getEligibilityNotes() + "\n" : "") + "Review: " + notes);
        }

        SupportBillingRefundInquiryEntity saved = refundInquiryRepository.save(entity);

        recordEvent(entity.getCaseId(), "REFUND_INQUIRY_REVIEWED", "Refund inquiry " + saved.getInquiryReference() + " transitioned to " + saved.getInquiryStatus(),
                principal, Map.of("reference", saved.getInquiryReference(), "status", saved.getInquiryStatus()));

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RefundInquiryResponse> getRefundInquiriesByCase(Long caseId) {
        return refundInquiryRepository.findByCaseIdOrderByCreatedAtDesc(caseId).stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public RefundInquiryResponse getRefundInquiryById(Long id) {
        SupportBillingRefundInquiryEntity entity = refundInquiryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Refund inquiry not found with id: " + id));
        return mapToResponse(entity);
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
                log.warn("Auditor Zero-Mutation Guard: Auditor attempted mutation in BillingRefundInquiryService");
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

    private RefundInquiryResponse mapToResponse(SupportBillingRefundInquiryEntity entity) {
        return RefundInquiryResponse.builder()
                .id(entity.getId())
                .inquiryReference(entity.getInquiryReference())
                .caseId(entity.getCaseId())
                .transactionId(entity.getTransactionId())
                .transactionNo(entity.getTransactionNo())
                .requestedAmount(entity.getRequestedAmount())
                .currency(entity.getCurrency())
                .refundReason(entity.getRefundReason())
                .customerJustification(entity.getCustomerJustification())
                .inquiryStatus(entity.getInquiryStatus())
                .eligibilityCheckPassed(entity.getEligibilityCheckPassed())
                .eligibilityNotes(entity.getEligibilityNotes())
                .financialEscalationReference(entity.getFinancialEscalationReference())
                .financialApproverId(entity.getFinancialApproverId())
                .financialApproverName(entity.getFinancialApproverName())
                .billingRefundId(entity.getBillingRefundId())
                .billingRefundNo(entity.getBillingRefundNo())
                .createdById(entity.getCreatedById())
                .createdByName(entity.getCreatedByName())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

