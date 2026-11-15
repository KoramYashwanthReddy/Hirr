package com.hyrrapp.modules.support.billing.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.InvoiceEntity;
import com.hyrrapp.modules.billing.entity.PaymentTransactionEntity;
import com.hyrrapp.modules.billing.entity.TransactionStatus;
import com.hyrrapp.modules.billing.repository.InvoiceRepository;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.support.billing.dto.*;
import com.hyrrapp.modules.support.billing.entity.*;
import com.hyrrapp.modules.support.billing.repository.*;
import com.hyrrapp.modules.support.billing.sanitizer.BillingSecretSanitizer;
import com.hyrrapp.modules.support.billing.service.PaymentTransactionInvestigationService;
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

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentTransactionInvestigationServiceImpl implements PaymentTransactionInvestigationService {

    private final PaymentTransactionRepository paymentTransactionRepository;
    private final SupportTransactionInvestigationRepository investigationRepository;
    private final SupportTransactionInvestigationNoteRepository noteRepository;
    private final SupportTransactionInvestigationEventRepository eventRepository;
    private final BillingPaymentReceiptRepository receiptRepository;
    private final InvoiceRepository invoiceRepository;
    private final SupportBillingCaseRepository billingCaseRepository;
    private final BillingSecretSanitizer secretSanitizer;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public TransactionInvestigationStatsResponse getStats(UserPrincipal principal) {
        long total = paymentTransactionRepository.count();
        long succeeded = paymentTransactionRepository.countByStatus(TransactionStatus.SUCCEEDED);
        long failed = paymentTransactionRepository.countByStatus(TransactionStatus.FAILED);
        long pending = paymentTransactionRepository.countByStatus(TransactionStatus.PENDING);
        long activeInvestigations = investigationRepository.countByStatus("INVESTIGATING") + investigationRepository.countByStatus("OPEN");
        long discrepancies = investigationRepository.countByDiscrepancyTypeNot("NONE");
        long invoices = invoiceRepository.count();
        long receipts = receiptRepository.count();

        return TransactionInvestigationStatsResponse.builder()
                .totalTransactions(total)
                .succeededTransactions(succeeded)
                .failedTransactions(failed)
                .pendingTransactions(pending)
                .activeInvestigations(activeInvestigations)
                .discrepanciesFlagged(discrepancies)
                .invoicesAvailable(invoices)
                .receiptsIssued(receipts)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TransactionDetailResponse> searchTransactions(String status, Long customerId, Long subscriptionId, String query, Pageable pageable, UserPrincipal principal) {
        TransactionStatus txStatus = null;
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            try {
                txStatus = TransactionStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {}
        }

        String cleanQuery = (query != null && !query.isBlank()) ? query.trim() : null;

        Page<PaymentTransactionEntity> page = paymentTransactionRepository.searchSupportTransactions(
                txStatus, customerId, subscriptionId, cleanQuery, pageable);

        List<TransactionDetailResponse> dtos = page.getContent().stream()
                .map(this::mapToDetailResponse)
                .collect(Collectors.toList());

        return new PageImpl<>(dtos, pageable, page.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public TransactionDetailResponse getTransactionDetail(Long transactionId, UserPrincipal principal) {
        PaymentTransactionEntity tx = paymentTransactionRepository.findById(transactionId)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found: " + transactionId));
        return mapToDetailResponse(tx);
    }

    @Override
    @Transactional(readOnly = true)
    public TransactionDetailResponse getTransactionByNo(String transactionNo, UserPrincipal principal) {
        PaymentTransactionEntity tx = paymentTransactionRepository.findByTransactionNo(transactionNo)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found with number: " + transactionNo));
        return mapToDetailResponse(tx);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DuplicateTransactionCandidateDto> findDuplicateCandidates(Long transactionId, UserPrincipal principal) {
        PaymentTransactionEntity target = paymentTransactionRepository.findById(transactionId)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found: " + transactionId));

        List<DuplicateTransactionCandidateDto> candidates = new ArrayList<>();

        // Check 1: Provider payment ID duplicates
        if (target.getProviderPaymentId() != null && !target.getProviderPaymentId().isBlank()) {
            List<PaymentTransactionEntity> byProviderId = paymentTransactionRepository
                    .findByProviderPaymentIdOrderByCreatedAtDesc(target.getProviderPaymentId());
            for (PaymentTransactionEntity match : byProviderId) {
                if (!match.getId().equals(target.getId())) {
                    candidates.add(DuplicateTransactionCandidateDto.builder()
                            .transactionId(match.getId())
                            .transactionNo(match.getTransactionNo())
                            .amount(match.getAmount())
                            .currency(match.getCurrency())
                            .status(match.getStatus().name())
                            .providerPaymentId(match.getProviderPaymentId())
                            .providerOrderId(match.getProviderOrderId())
                            .createdAt(match.getCreatedAt())
                            .similarityReason("MATCHING_PROVIDER_PAYMENT_ID")
                            .build());
                }
            }
        }

        // Check 2: Same customer, same amount within 24 hours
        LocalDateTime startWindow = target.getCreatedAt().minusHours(24);
        LocalDateTime endWindow = target.getCreatedAt().plusHours(24);
        List<PaymentTransactionEntity> recent = paymentTransactionRepository.findByCustomerIdAndCustomerType(
                target.getCustomerId(), target.getCustomerType());

        for (PaymentTransactionEntity tx : recent) {
            if (!tx.getId().equals(target.getId()) &&
                    tx.getAmount().compareTo(target.getAmount()) == 0 &&
                    tx.getCreatedAt().isAfter(startWindow) && tx.getCreatedAt().isBefore(endWindow)) {
                boolean alreadyAdded = candidates.stream().anyMatch(c -> c.getTransactionId().equals(tx.getId()));
                if (!alreadyAdded) {
                    candidates.add(DuplicateTransactionCandidateDto.builder()
                            .transactionId(tx.getId())
                            .transactionNo(tx.getTransactionNo())
                            .amount(tx.getAmount())
                            .currency(tx.getCurrency())
                            .status(tx.getStatus().name())
                            .providerPaymentId(tx.getProviderPaymentId())
                            .providerOrderId(tx.getProviderOrderId())
                            .createdAt(tx.getCreatedAt())
                            .similarityReason("REPEATED_ATTEMPT_WITHIN_WINDOW")
                            .build());
                }
            }
        }

        return candidates;
    }

    @Override
    @Transactional
    public TransactionInvestigationResponse createInvestigation(CreateTransactionInvestigationRequest request, UserPrincipal principal) {
        checkAuditorMutation(principal);

        PaymentTransactionEntity tx = paymentTransactionRepository.findById(request.getTransactionId())
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found: " + request.getTransactionId()));

        SupportBillingCaseEntity billingCase = null;
        if (request.getCaseId() != null) {
            billingCase = billingCaseRepository.findById(request.getCaseId())
                    .orElseThrow(() -> new ResourceNotFoundException("Billing case not found: " + request.getCaseId()));
        }

        long count = investigationRepository.count() + 1;
        String reference = String.format("TINV-%d-%04d", Year.now().getValue(), count);

        String failureClassification = request.getFailureClassification();
        if (failureClassification == null && tx.getStatus() == TransactionStatus.FAILED) {
            failureClassification = inferFailureClassification(tx.getFailureCode(), tx.getFailureReason());
        }

        SupportTransactionInvestigationEntity entity = SupportTransactionInvestigationEntity.builder()
                .investigationReference(reference)
                .transactionId(tx.getId())
                .caseId(billingCase != null ? billingCase.getId() : null)
                .category(request.getCategory() != null ? request.getCategory() : "PAYMENT_FAILURE_DIAGNOSIS")
                .status("OPEN")
                .priority(request.getPriority() != null ? request.getPriority() : "MEDIUM")
                .investigatorId(principal != null ? String.valueOf(principal.getId()) : "SYSTEM")
                .investigatorName(principal != null ? principal.getUsername() : "System Specialist")
                .failureClassification(failureClassification)
                .discrepancyType(request.getSuspectedDiscrepancy() != null ? request.getSuspectedDiscrepancy() : "NONE")
                .findingsSummary(secretSanitizer.sanitize(request.getInitialNotes()))
                .providerStatusSnapshot(tx.getStatus().name())
                .build();

        SupportTransactionInvestigationEntity saved = investigationRepository.save(entity);

        // Record initial event
        recordEvent(saved.getId(), tx.getId(), "INVESTIGATION_CREATED", null, "OPEN",
                principal, "Investigation created: " + reference, Collections.emptyMap());

        // Add initial note if provided
        if (request.getInitialNotes() != null && !request.getInitialNotes().isBlank()) {
            SupportTransactionInvestigationNoteEntity note = SupportTransactionInvestigationNoteEntity.builder()
                    .investigationId(saved.getId())
                    .authorId(principal != null ? String.valueOf(principal.getId()) : "SYSTEM")
                    .authorName(principal != null ? principal.getUsername() : "System Specialist")
                    .authorRole("BILLING_SUPPORT_SPECIALIST")
                    .noteType("DIAGNOSTIC")
                    .content(secretSanitizer.sanitize(request.getInitialNotes()))
                    .confidential(true)
                    .build();
            noteRepository.save(note);
        }

        return mapToInvestigationResponse(saved, tx, billingCase);
    }

    @Override
    @Transactional(readOnly = true)
    public TransactionInvestigationResponse getInvestigationById(Long investigationId, UserPrincipal principal) {
        SupportTransactionInvestigationEntity entity = investigationRepository.findById(investigationId)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction investigation not found: " + investigationId));
        PaymentTransactionEntity tx = paymentTransactionRepository.findById(entity.getTransactionId()).orElse(null);
        SupportBillingCaseEntity billingCase = entity.getCaseId() != null
                ? billingCaseRepository.findById(entity.getCaseId()).orElse(null) : null;
        return mapToInvestigationResponse(entity, tx, billingCase);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TransactionInvestigationResponse> getInvestigationsByTransactionId(Long transactionId, UserPrincipal principal) {
        PaymentTransactionEntity tx = paymentTransactionRepository.findById(transactionId).orElse(null);
        return investigationRepository.findByTransactionId(transactionId).stream()
                .map(i -> {
                    SupportBillingCaseEntity c = i.getCaseId() != null ? billingCaseRepository.findById(i.getCaseId()).orElse(null) : null;
                    return mapToInvestigationResponse(i, tx, c);
                })
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TransactionInvestigationResponse> searchInvestigations(String status, String category, String discrepancyType, String query, Pageable pageable, UserPrincipal principal) {
        String cleanStatus = (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) ? status.trim().toUpperCase(Locale.ROOT) : null;
        String cleanCat = (category != null && !category.isBlank() && !"ALL".equalsIgnoreCase(category)) ? category.trim() : null;
        String cleanDisc = (discrepancyType != null && !discrepancyType.isBlank() && !"ALL".equalsIgnoreCase(discrepancyType)) ? discrepancyType.trim() : null;
        String cleanQuery = (query != null && !query.isBlank()) ? query.trim() : null;

        Page<SupportTransactionInvestigationEntity> page = investigationRepository.searchInvestigations(
                cleanStatus, cleanCat, cleanDisc, cleanQuery, pageable);

        List<TransactionInvestigationResponse> dtos = page.getContent().stream()
                .map(i -> {
                    PaymentTransactionEntity tx = paymentTransactionRepository.findById(i.getTransactionId()).orElse(null);
                    SupportBillingCaseEntity c = i.getCaseId() != null ? billingCaseRepository.findById(i.getCaseId()).orElse(null) : null;
                    return mapToInvestigationResponse(i, tx, c);
                })
                .collect(Collectors.toList());

        return new PageImpl<>(dtos, pageable, page.getTotalElements());
    }

    @Override
    @Transactional
    public TransactionInvestigationResponse updateInvestigation(Long investigationId, UpdateTransactionInvestigationRequest request, UserPrincipal principal) {
        checkAuditorMutation(principal);

        SupportTransactionInvestigationEntity entity = investigationRepository.findById(investigationId)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction investigation not found: " + investigationId));

        String oldStatus = entity.getStatus();
        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            validateInvestigationTransition(oldStatus, request.getStatus());
            entity.setStatus(request.getStatus().trim().toUpperCase(Locale.ROOT));
        }

        if (request.getPriority() != null) entity.setPriority(request.getPriority().trim().toUpperCase(Locale.ROOT));
        if (request.getFailureClassification() != null) entity.setFailureClassification(request.getFailureClassification().trim());
        if (request.getDiscrepancyType() != null) entity.setDiscrepancyType(request.getDiscrepancyType().trim());
        if (request.getFindingsSummary() != null) entity.setFindingsSummary(secretSanitizer.sanitize(request.getFindingsSummary()));
        if (request.getCaseId() != null) entity.setCaseId(request.getCaseId());

        SupportTransactionInvestigationEntity saved = investigationRepository.save(entity);

        if (request.getStatus() != null && !request.getStatus().equalsIgnoreCase(oldStatus)) {
            recordEvent(saved.getId(), saved.getTransactionId(), "STATUS_UPDATED", oldStatus, saved.getStatus(),
                    principal, "Investigation status changed to " + saved.getStatus(), Collections.emptyMap());
        }

        PaymentTransactionEntity tx = paymentTransactionRepository.findById(saved.getTransactionId()).orElse(null);
        SupportBillingCaseEntity billingCase = saved.getCaseId() != null ? billingCaseRepository.findById(saved.getCaseId()).orElse(null) : null;
        return mapToInvestigationResponse(saved, tx, billingCase);
    }

    @Override
    @Transactional
    public TransactionInvestigationResponse resolveInvestigation(Long investigationId, ResolveTransactionInvestigationRequest request, UserPrincipal principal) {
        checkAuditorMutation(principal);

        SupportTransactionInvestigationEntity entity = investigationRepository.findById(investigationId)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction investigation not found: " + investigationId));

        String oldStatus = entity.getStatus();
        entity.setStatus("RESOLVED");
        entity.setResolutionOutcome(request.getOutcome());
        entity.setResolutionSummary(secretSanitizer.sanitize(request.getSummary()));
        entity.setEscalationDepartment(request.getEscalationDepartment());
        entity.setResolvedAt(LocalDateTime.now());
        entity.setResolvedBy(principal != null ? principal.getUsername() : "System Specialist");

        SupportTransactionInvestigationEntity saved = investigationRepository.save(entity);

        recordEvent(saved.getId(), saved.getTransactionId(), "INVESTIGATION_RESOLVED", oldStatus, "RESOLVED",
                principal, "Investigation resolved with outcome: " + request.getOutcome(),
                Map.of("outcome", request.getOutcome()));

        PaymentTransactionEntity tx = paymentTransactionRepository.findById(saved.getTransactionId()).orElse(null);
        SupportBillingCaseEntity billingCase = saved.getCaseId() != null ? billingCaseRepository.findById(saved.getCaseId()).orElse(null) : null;
        return mapToInvestigationResponse(saved, tx, billingCase);
    }

    @Override
    @Transactional
    public InvestigationNoteResponse addInvestigationNote(Long investigationId, CreateInvestigationNoteRequest request, UserPrincipal principal) {
        checkAuditorMutation(principal);

        SupportTransactionInvestigationEntity investigation = investigationRepository.findById(investigationId)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction investigation not found: " + investigationId));

        SupportTransactionInvestigationNoteEntity note = SupportTransactionInvestigationNoteEntity.builder()
                .investigationId(investigation.getId())
                .authorId(principal != null ? String.valueOf(principal.getId()) : "SYSTEM")
                .authorName(principal != null ? principal.getUsername() : "System Specialist")
                .authorRole("BILLING_SUPPORT_SPECIALIST")
                .noteType(request.getNoteType() != null ? request.getNoteType() : "DIAGNOSTIC")
                .content(secretSanitizer.sanitize(request.getContent()))
                .confidential(true)
                .build();

        SupportTransactionInvestigationNoteEntity saved = noteRepository.save(note);

        recordEvent(investigation.getId(), investigation.getTransactionId(), "NOTE_ADDED", null, null,
                principal, "Internal diagnostic note added", Map.of("noteId", saved.getId()));

        return mapToNoteResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InvestigationNoteResponse> getInvestigationNotes(Long investigationId, UserPrincipal principal) {
        return noteRepository.findByInvestigationIdOrderByCreatedAtDesc(investigationId).stream()
                .map(this::mapToNoteResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<TransactionInvestigationEventResponse> getInvestigationEvents(Long investigationId, UserPrincipal principal) {
        return eventRepository.findByInvestigationIdOrderByCreatedAtDesc(investigationId).stream()
                .map(e -> TransactionInvestigationEventResponse.builder()
                        .id(e.getId())
                        .investigationId(e.getInvestigationId())
                        .transactionId(e.getTransactionId())
                        .eventType(e.getEventType())
                        .previousStatus(e.getPreviousStatus())
                        .newStatus(e.getNewStatus())
                        .actorId(e.getActorId())
                        .actorName(e.getActorName())
                        .description(e.getDescription())
                        .metadataJson(e.getMetadataJson())
                        .createdAt(e.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    private void validateInvestigationTransition(String from, String to) {
        if (from.equalsIgnoreCase(to)) return;
        Map<String, Set<String>> validTransitions = Map.of(
                "OPEN", Set.of("INVESTIGATING", "DISCREPANCY_FOUND", "ESCALATED", "CLOSED"),
                "INVESTIGATING", Set.of("DISCREPANCY_FOUND", "ESCALATED", "RESOLVED", "CLOSED"),
                "DISCREPANCY_FOUND", Set.of("INVESTIGATING", "ESCALATED", "RESOLVED", "CLOSED"),
                "ESCALATED", Set.of("INVESTIGATING", "RESOLVED", "CLOSED"),
                "RESOLVED", Set.of("INVESTIGATING", "CLOSED"),
                "CLOSED", Set.of("OPEN", "INVESTIGATING")
        );

        Set<String> allowed = validTransitions.getOrDefault(from, Collections.emptySet());
        if (!allowed.contains(to)) {
            throw new BadRequestException("Illegal transaction investigation status transition from " + from + " to " + to);
        }
    }

    private String inferFailureClassification(String failureCode, String failureReason) {
        if (failureCode == null) return "UNKNOWN_FAILURE";
        String code = failureCode.toLowerCase(Locale.ROOT);
        if (code.contains("insufficient") || code.contains("funds")) return "INSUFFICIENT_FUNDS";
        if (code.contains("decline") || code.contains("card") || code.contains("rejected")) return "PAYMENT_METHOD_REJECTED";
        if (code.contains("timeout") || code.contains("timed_out")) return "NETWORK_TIMEOUT";
        if (code.contains("provider") || code.contains("gateway") || code.contains("503") || code.contains("502")) return "PROVIDER_UNAVAILABLE";
        if (code.contains("webhook") || code.contains("signature")) return "WEBHOOK_VERIFICATION_FAILURE";
        if (code.contains("auth") || code.contains("config") || code.contains("unauthorized")) return "CONFIGURATION_AUTHENTICATION_FAILURE";
        if (code.contains("action") || code.contains("otp") || code.contains("3ds")) return "CUSTOMER_ACTION_REQUIRED";
        return "INTERNAL_PROCESSING_FAILURE";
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
                log.warn("Auditor Zero-Mutation Guard: Auditor attempted mutation in PaymentTransactionInvestigationService");
                throw new AccessDeniedException("Auditor Zero-Mutation Guard: Read-only auditor cannot mutate transaction investigations");
            }
        }
    }

    private void recordEvent(Long investigationId, Long transactionId, String eventType,
                             String prevStatus, String newStatus, UserPrincipal principal,
                             String description, Map<String, Object> meta) {
        String metaJson = null;
        try {
            metaJson = objectMapper.writeValueAsString(meta);
        } catch (Exception ignored) {}

        SupportTransactionInvestigationEventEntity event = SupportTransactionInvestigationEventEntity.builder()
                .investigationId(investigationId)
                .transactionId(transactionId)
                .eventType(eventType)
                .previousStatus(prevStatus)
                .newStatus(newStatus)
                .actorId(principal != null ? String.valueOf(principal.getId()) : "SYSTEM")
                .actorName(principal != null ? principal.getUsername() : "System")
                .description(secretSanitizer.sanitize(description))
                .metadataJson(metaJson)
                .build();

        eventRepository.save(event);
    }

    private TransactionDetailResponse mapToDetailResponse(PaymentTransactionEntity tx) {
        Optional<InvoiceEntity> invOpt = invoiceRepository.findByTransactionId(tx.getId());
        Optional<BillingPaymentReceiptEntity> rcptOpt = receiptRepository.findByTransactionId(tx.getId());
        List<SupportTransactionInvestigationEntity> invs = investigationRepository.findByTransactionId(tx.getId());
        SupportTransactionInvestigationEntity activeInv = invs.stream()
                .filter(i -> !"RESOLVED".equals(i.getStatus()) && !"CLOSED".equals(i.getStatus()))
                .findFirst().orElse(null);

        SupportBillingCaseEntity billingCase = null;
        if (activeInv != null && activeInv.getCaseId() != null) {
            billingCase = billingCaseRepository.findById(activeInv.getCaseId()).orElse(null);
        }

        return TransactionDetailResponse.builder()
                .id(tx.getId())
                .transactionNo(tx.getTransactionNo())
                .customerId(tx.getCustomerId())
                .customerType(tx.getCustomerType() != null ? tx.getCustomerType().name() : "INDIVIDUAL")
                .customerName(tx.getCustomerName())
                .customerEmail(tx.getCustomerEmail())
                .subscriptionId(tx.getSubscriptionId())
                .billingAccountId(tx.getBillingAccountId())
                .planId(tx.getPlanId())
                .addonId(tx.getAddonId())
                .amount(tx.getAmount())
                .currency(tx.getCurrency() != null ? tx.getCurrency() : "INR")
                .provider(tx.getProvider() != null ? tx.getProvider().name() : "RAZORPAY")
                .providerOrderId(tx.getProviderOrderId())
                .providerPaymentId(tx.getProviderPaymentId())
                .status(tx.getStatus() != null ? tx.getStatus().name() : "PENDING")
                .maskedPaymentMethod(secretSanitizer.maskCardNumber(tx.getTransactionNo()))
                .failureCode(tx.getFailureCode())
                .failureReason(tx.getFailureReason())
                .idempotencyKey(tx.getIdempotencyKey())
                .lastStatusCheckAt(tx.getLastStatusCheckAt())
                .verificationOutcome(tx.getVerificationOutcome())
                .verificationMethod(tx.getVerificationMethod())
                .verificationDiscrepancy(tx.getVerificationDiscrepancy())
                .verifiedAt(tx.getVerifiedAt())
                .verifiedBy(tx.getVerifiedBy())
                .createdAt(tx.getCreatedAt())
                .updatedAt(tx.getUpdatedAt())
                .associatedInvoiceId(invOpt.map(InvoiceEntity::getId).orElse(null))
                .associatedInvoiceNumber(invOpt.map(InvoiceEntity::getInvoiceNumber).orElse(null))
                .associatedInvoiceStatus(invOpt.map(i -> i.getStatus().name()).orElse(null))
                .associatedReceiptId(rcptOpt.map(BillingPaymentReceiptEntity::getId).orElse(null))
                .associatedReceiptNumber(rcptOpt.map(BillingPaymentReceiptEntity::getReceiptNumber).orElse(null))
                .associatedReceiptStatus(rcptOpt.map(BillingPaymentReceiptEntity::getStatus).orElse(null))
                .activeInvestigationId(activeInv != null ? activeInv.getId() : null)
                .activeInvestigationReference(activeInv != null ? activeInv.getInvestigationReference() : null)
                .activeInvestigationStatus(activeInv != null ? activeInv.getStatus() : null)
                .associatedCaseId(billingCase != null ? billingCase.getId() : null)
                .associatedCaseReference(billingCase != null ? billingCase.getCaseReference() : null)
                .build();
    }

    private TransactionInvestigationResponse mapToInvestigationResponse(
            SupportTransactionInvestigationEntity entity, PaymentTransactionEntity tx, SupportBillingCaseEntity billingCase) {
        return TransactionInvestigationResponse.builder()
                .id(entity.getId())
                .investigationReference(entity.getInvestigationReference())
                .transactionId(entity.getTransactionId())
                .transactionNo(tx != null ? tx.getTransactionNo() : null)
                .caseId(entity.getCaseId())
                .caseReference(billingCase != null ? billingCase.getCaseReference() : null)
                .category(entity.getCategory())
                .status(entity.getStatus())
                .priority(entity.getPriority())
                .investigatorId(entity.getInvestigatorId())
                .investigatorName(entity.getInvestigatorName())
                .failureClassification(entity.getFailureClassification())
                .discrepancyType(entity.getDiscrepancyType())
                .findingsSummary(entity.getFindingsSummary())
                .providerStatusSnapshot(entity.getProviderStatusSnapshot())
                .resolutionSummary(entity.getResolutionSummary())
                .resolutionOutcome(entity.getResolutionOutcome())
                .escalationDepartment(entity.getEscalationDepartment())
                .resolvedAt(entity.getResolvedAt())
                .resolvedBy(entity.getResolvedBy())
                .version(entity.getVersion())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private InvestigationNoteResponse mapToNoteResponse(SupportTransactionInvestigationNoteEntity note) {
        return InvestigationNoteResponse.builder()
                .id(note.getId())
                .investigationId(note.getInvestigationId())
                .authorId(note.getAuthorId())
                .authorName(note.getAuthorName())
                .authorRole(note.getAuthorRole())
                .noteType(note.getNoteType())
                .content(note.getContent())
                .confidential(note.isConfidential())
                .createdAt(note.getCreatedAt())
                .build();
    }
}

