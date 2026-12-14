package com.hyrrapp.common.financial.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.hyrrapp.common.financial.dto.*;
import com.hyrrapp.common.financial.entity.*;
import com.hyrrapp.common.financial.repository.*;
import com.hyrrapp.common.financial.service.FinancialTransactionService;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class FinancialTransactionServiceImpl implements FinancialTransactionService {

    private final FinancialTransactionRepository transactionRepository;
    private final FinancialIdempotencyKeyRepository idempotencyKeyRepository;
    private final FinancialWebhookEventRepository webhookEventRepository;
    private final FinancialRefundOperationRepository refundRepository;
    private final FinancialAdjustmentRepository adjustmentRepository;
    private final FinancialReconciliationRunRepository reconciliationRunRepository;
    private final FinancialReconciliationRecordRepository reconciliationRecordRepository;
    private final FinancialAuditLedgerRepository auditLedgerRepository;
    private final ObjectMapper objectMapper;

    private static final String CATALOG_RESOURCE = "architecture/financial-transaction-integrity-idempotency-reconciliation-catalog.json";
    @Value("${hyrrapp.payment.razorpay.webhook-secret:}")
    private String webhookSecret;

    private static final Map<String, BigDecimal> PLAN_PRICING = Map.of(
            "STARTER", new BigDecimal("999.0000"),
            "PROFESSIONAL", new BigDecimal("2999.0000"),
            "ENTERPRISE", new BigDecimal("9999.0000"),
            "PLATINUM", new BigDecimal("19999.0000")
    );

    private static final Map<String, Set<String>> VALID_TRANSITIONS = Map.ofEntries(
            Map.entry("CREATED", Set.of("INITIATED", "CANCELLED", "FAILED")),
            Map.entry("INITIATED", Set.of("PENDING", "AUTHORIZED", "CAPTURED", "FAILED", "CANCELLED")),
            Map.entry("PENDING", Set.of("AUTHORIZED", "CAPTURED", "FAILED", "CANCELLED", "REQUIRES_REVIEW")),
            Map.entry("AUTHORIZED", Set.of("CAPTURED", "FAILED", "CANCELLED", "REQUIRES_REVIEW")),
            Map.entry("CAPTURED", Set.of("REFUND_PENDING", "PARTIALLY_REFUNDED", "REFUNDED", "REQUIRES_REVIEW")),
            Map.entry("REFUND_PENDING", Set.of("PARTIALLY_REFUNDED", "REFUNDED", "CAPTURED", "REQUIRES_REVIEW")),
            Map.entry("PARTIALLY_REFUNDED", Set.of("REFUND_PENDING", "PARTIALLY_REFUNDED", "REFUNDED", "REQUIRES_REVIEW")),
            Map.entry("REFUNDED", Set.of("REQUIRES_REVIEW")),
            Map.entry("FAILED", Set.of("REQUIRES_REVIEW")),
            Map.entry("CANCELLED", Set.of("REQUIRES_REVIEW")),
            Map.entry("REQUIRES_REVIEW", Set.of("CAPTURED", "FAILED", "CANCELLED", "REFUNDED", "PARTIALLY_REFUNDED"))
    );

    @Override
    public FinancialCatalogDto getCatalog() {
        try {
            ClassPathResource resource = new ClassPathResource(CATALOG_RESOURCE);
            if (resource.exists()) {
                try (InputStream is = resource.getInputStream()) {
                    return objectMapper.readValue(is, FinancialCatalogDto.class);
                }
            }
        } catch (Exception ex) {
            log.warn("Failed to load financial catalog from classpath, falling back: {}", ex.getMessage());
        }
        return buildFallbackCatalog();
    }

    @Override
    public FinancialSummaryDto getSummary(UserPrincipal principal) {
        List<FinancialTransactionEntity> all = transactionRepository.findAllByOrderByCreatedAtDesc();
        if (isCompanyScoped(principal)) {
            Long cid = getPrincipalCompanyId(principal);
            all = all.stream().filter(t -> Objects.equals(t.getCompanyId(), cid)).collect(Collectors.toList());
        }

        BigDecimal totalSettled = BigDecimal.ZERO;
        BigDecimal totalRefunded = BigDecimal.ZERO;
        Map<String, Long> statusBreakdown = new HashMap<>();
        Map<String, Long> reconciliationBreakdown = new HashMap<>();

        long captured = 0, pending = 0, failed = 0, refundPending = 0, refunded = 0, requiresReview = 0;

        for (FinancialTransactionEntity tx : all) {
            statusBreakdown.put(tx.getStatus(), statusBreakdown.getOrDefault(tx.getStatus(), 0L) + 1);
            reconciliationBreakdown.put(tx.getReconciliationStatus(), reconciliationBreakdown.getOrDefault(tx.getReconciliationStatus(), 0L) + 1);

            if ("CAPTURED".equalsIgnoreCase(tx.getStatus())) {
                captured++;
                totalSettled = totalSettled.add(tx.getAmount());
            } else if ("PENDING".equalsIgnoreCase(tx.getStatus()) || "INITIATED".equalsIgnoreCase(tx.getStatus())) {
                pending++;
            } else if ("FAILED".equalsIgnoreCase(tx.getStatus())) {
                failed++;
            } else if ("REFUND_PENDING".equalsIgnoreCase(tx.getStatus())) {
                refundPending++;
            } else if ("REFUNDED".equalsIgnoreCase(tx.getStatus()) || "PARTIALLY_REFUNDED".equalsIgnoreCase(tx.getStatus())) {
                refunded++;
            } else if ("REQUIRES_REVIEW".equalsIgnoreCase(tx.getStatus())) {
                requiresReview++;
            }

            if (tx.getRefundedAmount() != null) {
                totalRefunded = totalRefunded.add(tx.getRefundedAmount());
            }
        }

        long totalDiscrepancies = reconciliationRecordRepository.count();
        long openDiscrepancies = reconciliationRecordRepository.countByResolutionStatus("OPEN");
        long resolvedDiscrepancies = reconciliationRecordRepository.countByResolutionStatus("RESOLVED");

        return FinancialSummaryDto.builder()
                .totalTransactions(all.size())
                .totalSettledVolume(totalSettled.setScale(4, RoundingMode.HALF_EVEN))
                .totalRefundedVolume(totalRefunded.setScale(4, RoundingMode.HALF_EVEN))
                .netVolume(totalSettled.subtract(totalRefunded).setScale(4, RoundingMode.HALF_EVEN))
                .capturedCount(captured)
                .pendingCount(pending)
                .failedCount(failed)
                .refundPendingCount(refundPending)
                .refundedCount(refunded)
                .requiresReviewCount(requiresReview)
                .totalDiscrepancies(totalDiscrepancies)
                .openDiscrepancies(openDiscrepancies)
                .resolvedDiscrepancies(resolvedDiscrepancies)
                .statusBreakdown(statusBreakdown)
                .reconciliationBreakdown(reconciliationBreakdown)
                .build();
    }

    @Override
    public List<FinancialTransactionDto> listTransactions(String status, String provider, Long companyId, UserPrincipal principal) {
        List<FinancialTransactionEntity> list = transactionRepository.findAllByOrderByCreatedAtDesc();

        if (isCompanyScoped(principal)) {
            Long userCid = getPrincipalCompanyId(principal);
            list = list.stream().filter(t -> Objects.equals(t.getCompanyId(), userCid)).collect(Collectors.toList());
        } else if (companyId != null) {
            list = list.stream().filter(t -> Objects.equals(t.getCompanyId(), companyId)).collect(Collectors.toList());
        }

        if (status != null && !status.isBlank()) {
            list = list.stream().filter(t -> status.equalsIgnoreCase(t.getStatus())).collect(Collectors.toList());
        }

        if (provider != null && !provider.isBlank()) {
            list = list.stream().filter(t -> provider.equalsIgnoreCase(t.getProvider())).collect(Collectors.toList());
        }

        return list.stream().map(this::mapToDto).collect(Collectors.toList());
    }

    @Override
    public FinancialTransactionDto getTransaction(String transactionReference, UserPrincipal principal) {
        FinancialTransactionEntity entity = transactionRepository.findByTransactionReference(transactionReference)
                .orElseThrow(() -> new NoSuchElementException("Transaction not found: " + transactionReference));

        validateTenantAccess(entity.getCompanyId(), principal);
        return mapToDto(entity);
    }

    @Override
    @Transactional
    public FinancialTransactionDto initiatePayment(InitiatePaymentRequest request, UserPrincipal principal) {
        checkAuditorMutationGuard(principal, "initiate payment");

        if (request.getIdempotencyKey() == null || request.getIdempotencyKey().isBlank()) {
            throw new IllegalArgumentException("Idempotency key is required");
        }

        String scope = "FINANCIAL_PAYMENT_INIT";
        String requestPayloadStr = serializePayload(request);
        String requestHash = calculateSha256(requestPayloadStr);

        Optional<FinancialIdempotencyKeyEntity> existingKeyOpt = idempotencyKeyRepository
                .findByIdempotencyKeyAndScope(request.getIdempotencyKey(), scope);

        if (existingKeyOpt.isPresent()) {
            FinancialIdempotencyKeyEntity existingKey = existingKeyOpt.get();
            if ("IN_FLIGHT".equalsIgnoreCase(existingKey.getStatus())) {
                throw new IllegalStateException("Concurrent transaction in progress for idempotency key: " + request.getIdempotencyKey());
            }
            if (!Objects.equals(existingKey.getRequestHash(), requestHash)) {
                throw new IllegalArgumentException("Idempotency key reused with different request payload");
            }
            if (existingKey.getResponsePayloadJson() != null) {
                try {
                    return objectMapper.readValue(existingKey.getResponsePayloadJson(), FinancialTransactionDto.class);
                } catch (Exception ex) {
                    log.warn("Failed to deserialize cached response payload, returning transaction from repository", ex);
                }
            }
        }

        // Authoritative Pricing & Anti-Tamper Guard (INV-FIN-02)
        BigDecimal expectedAmount = null;
        if (request.getPlanCode() != null && !request.getPlanCode().isBlank()) {
            String planUpper = request.getPlanCode().toUpperCase();
            if (PLAN_PRICING.containsKey(planUpper)) {
                expectedAmount = PLAN_PRICING.get(planUpper);
            }
        }

        BigDecimal finalAmount = request.getAmount();
        if (expectedAmount != null) {
            if (finalAmount != null && finalAmount.setScale(4, RoundingMode.HALF_EVEN).compareTo(expectedAmount.setScale(4, RoundingMode.HALF_EVEN)) != 0) {
                throw new SecurityException("Authoritative pricing check failed: client-supplied amount [" + finalAmount +
                        "] does not match verified plan price [" + expectedAmount + "] for plan [" + request.getPlanCode() + "]");
            }
            finalAmount = expectedAmount;
        }

        if (finalAmount == null || finalAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Transaction amount must be strictly positive");
        }

        finalAmount = finalAmount.setScale(4, RoundingMode.HALF_EVEN);

        Long effectiveCompanyId = request.getCompanyId();
        if (effectiveCompanyId == null) {
            effectiveCompanyId = getPrincipalCompanyId(principal);
        }
        Long effectiveUserId = request.getUserId();
        if (effectiveUserId == null && principal != null) {
            effectiveUserId = principal.getId();
        }

        // Save in-flight idempotency record
        FinancialIdempotencyKeyEntity idempotencyRecord = existingKeyOpt.orElse(
                FinancialIdempotencyKeyEntity.builder()
                        .idempotencyKey(request.getIdempotencyKey())
                        .scope(scope)
                        .requestHash(requestHash)
                        .status("IN_FLIGHT")
                        .expiresAt(Instant.now().plus(Duration.ofHours(24)))
                        .build()
        );
        idempotencyKeyRepository.save(idempotencyRecord);

        String txRef = "FTX-" + Instant.now().toEpochMilli() + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        String orderId = "order_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);

        FinancialTransactionEntity entity = FinancialTransactionEntity.builder()
                .transactionReference(txRef)
                .businessOperationId(request.getBusinessOperationId())
                .userId(effectiveUserId)
                .companyId(effectiveCompanyId)
                .subscriptionReference(request.getSubscriptionReference() != null ? request.getSubscriptionReference() : "SUB-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .provider(request.getProvider() != null ? request.getProvider().toUpperCase() : "RAZORPAY")
                .providerOrderId(orderId)
                .amount(finalAmount)
                .currency(request.getCurrency() != null ? request.getCurrency().toUpperCase() : "INR")
                .transactionType("PAYMENT")
                .status("CREATED")
                .reconciliationStatus("PENDING")
                .idempotencyKey(request.getIdempotencyKey())
                .refundedAmount(BigDecimal.ZERO.setScale(4, RoundingMode.HALF_EVEN))
                .entitlementApplied(false)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        FinancialTransactionEntity saved = transactionRepository.save(entity);

        recordAuditEntry(saved.getTransactionReference(), "PAYMENT_INITIATED", null, "CREATED",
                getActorUsername(principal), getActorRole(principal), Map.of("amount", finalAmount, "orderId", orderId));

        FinancialTransactionDto dto = mapToDto(saved);

        // Update idempotency to COMPLETED
        idempotencyRecord.setStatus("COMPLETED");
        idempotencyRecord.setResponsePayloadJson(serializePayload(dto));
        idempotencyKeyRepository.save(idempotencyRecord);

        return dto;
    }

    @Override
    @Transactional
    public FinancialTransactionDto updateTransactionStatus(String transactionReference, UpdateTransactionStatusRequest request, UserPrincipal principal) {
        checkAuditorMutationGuard(principal, "update transaction status");

        FinancialTransactionEntity entity = transactionRepository.findByTransactionReference(transactionReference)
                .orElseThrow(() -> new NoSuchElementException("Transaction not found: " + transactionReference));

        validateTenantAccess(entity.getCompanyId(), principal);

        String previousState = entity.getStatus();
        String targetState = request.getStatus().toUpperCase();

        validateStateTransition(previousState, targetState);

        entity.setStatus(targetState);
        entity.setUpdatedAt(Instant.now());

        if (request.getProviderPaymentId() != null && !request.getProviderPaymentId().isBlank()) {
            entity.setProviderPaymentId(request.getProviderPaymentId());
        }

        if (request.getFailureReason() != null) {
            entity.setFailureReason(request.getFailureReason());
        }

        // Entitlement Synchronization & Double-Credit Prevention (INV-FIN-06)
        if ("CAPTURED".equalsIgnoreCase(targetState)) {
            if (!Boolean.TRUE.equals(entity.getEntitlementApplied())) {
                entity.setEntitlementApplied(true);
                entity.setCompletedAt(Instant.now());
                log.info("Entitlements activated for subscription [{}] under transaction [{}]",
                        entity.getSubscriptionReference(), entity.getTransactionReference());
            } else {
                log.warn("Entitlements already applied for transaction [{}], duplicate activation prevented", entity.getTransactionReference());
            }
        }

        if (request.getEntitlementApplied() != null) {
            entity.setEntitlementApplied(request.getEntitlementApplied());
        }

        FinancialTransactionEntity updated = transactionRepository.save(entity);

        recordAuditEntry(updated.getTransactionReference(), "STATUS_TRANSITION", previousState, targetState,
                getActorUsername(principal), getActorRole(principal), Map.of("notes", request.getNotes() != null ? request.getNotes() : ""));

        return mapToDto(updated);
    }

    @Override
    @Transactional
    public Map<String, Object> processWebhookEvent(ProcessWebhookRequest request, UserPrincipal principal) {
        requireFinancialWebhookOperator(principal);
        if (request == null || !"RAZORPAY".equalsIgnoreCase(request.getProvider())
                || request.getProviderEventId() == null || request.getProviderEventId().isBlank()
                || request.getPayload() == null || request.getPayload().isBlank()) {
            throw new IllegalArgumentException("Invalid financial webhook request");
        }
        if (webhookSecret == null || webhookSecret.isBlank()) {
            throw new IllegalStateException("Financial webhook verification is not configured");
        }
        if (!verifyHmacSha256(request.getPayload(), request.getSignature(), webhookSecret)) {
            throw new AccessDeniedException("Webhook signature verification failed");
        }
        String targetState = determineStateFromEventType(request.getEventType());
        if (targetState == null) throw new IllegalArgumentException("Unsupported financial webhook event type");

        Optional<FinancialWebhookEventEntity> previous = webhookEventRepository.findByProviderEventId(request.getProviderEventId());
        if (previous.isPresent()) {
            return duplicateWebhookResult(previous.get(), request);
        }

        JsonNode payload;
        try {
            payload = objectMapper.readTree(request.getPayload());
        } catch (Exception ex) {
            throw new IllegalArgumentException("Invalid webhook payload", ex);
        }
        if (payload == null || !payload.isObject()) throw new IllegalArgumentException("Invalid webhook payload");
        String signedEventType = payload.hasNonNull("event") ? payload.path("event").asText(null)
                : payload.path("event_type").asText(null);
        String signedEventId = payload.hasNonNull("id") ? payload.path("id").asText(null)
                : payload.path("event_id").asText(null);
        if (signedEventId == null) signedEventId = "evt_hash_" + calculateSha256(request.getPayload());
        if (!request.getProviderEventId().equals(signedEventId)
                || !request.getEventType().equals(signedEventType)) {
            throw new AccessDeniedException("Webhook event metadata does not match signed payload");
        }
        JsonNode payment = payload.path("payload").path("payment").path("entity");
        if (payload.has("event") && (!payment.isObject() || !payment.hasNonNull("amount")
                || !payment.hasNonNull("currency"))) {
            throw new IllegalArgumentException("Razorpay payment event is missing payment details");
        }
        String paymentId = payment.isObject() ? payment.path("id").asText(null) : payload.path("payment_id").asText(null);
        String orderId = payment.isObject() ? payment.path("order_id").asText(null) : payload.path("order_id").asText(null);
        String reference = payload.path("transaction_reference").asText(null);
        if ((reference == null || reference.isBlank()) && (paymentId == null || paymentId.isBlank())
                && (orderId == null || orderId.isBlank())) {
            throw new IllegalArgumentException("Webhook has no transaction identifier");
        }
        FinancialTransactionEntity tx = resolveWebhookTransaction(reference, paymentId, orderId);
        // The transaction lock serializes concurrent deliveries for the same payment.
        // Recheck after acquiring it so a delivery that raced the first lookup is idempotent.
        Optional<FinancialWebhookEventEntity> concurrent = webhookEventRepository.findByProviderEventId(request.getProviderEventId());
        if (concurrent.isPresent()) return duplicateWebhookResult(concurrent.get(), request);
        if (!"RAZORPAY".equalsIgnoreCase(tx.getProvider())
                || (paymentId != null && tx.getProviderPaymentId() != null && !paymentId.equals(tx.getProviderPaymentId()))
                || (orderId != null && tx.getProviderOrderId() != null && !orderId.equals(tx.getProviderOrderId()))) {
            throw new AccessDeniedException("Webhook identifiers do not match the transaction");
        }
        if (payment.isObject() && payment.hasNonNull("amount") && payment.hasNonNull("currency")) {
            if (!payment.path("amount").isIntegralNumber()
                    || !payment.path("amount").canConvertToLong()
                    || tx.getAmount() == null
                    || tx.getAmount().compareTo(BigDecimal.valueOf(payment.path("amount").longValue(), 2)) != 0
                    || !payment.path("currency").asText().equalsIgnoreCase(tx.getCurrency())) {
                throw new AccessDeniedException("Webhook amount or currency does not match the transaction");
            }
        }

        String eventId = "WHE-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        String processingStatus = "PROCESSED";
        if (!tx.getStatus().equalsIgnoreCase(targetState)
                && !isRegressiveStateTransition(tx.getStatus(), targetState)
                && VALID_TRANSITIONS.getOrDefault(tx.getStatus(), Set.of()).contains(targetState)) {
            String previousState = tx.getStatus();
            tx.setStatus(targetState);
            tx.setUpdatedAt(Instant.now());
            if (paymentId != null) tx.setProviderPaymentId(paymentId);
            if ("CAPTURED".equals(targetState) && !Boolean.TRUE.equals(tx.getEntitlementApplied())) {
                tx.setEntitlementApplied(true);
                tx.setCompletedAt(Instant.now());
            }
            transactionRepository.save(tx);
            recordAuditEntry(tx.getTransactionReference(), "WEBHOOK_STATUS_UPDATE", previousState, targetState,
                    principal.getUsername(), "FINANCIAL_WEBHOOK_OPERATOR", Map.of("eventType", request.getEventType(), "eventId", eventId));
        } else if (!tx.getStatus().equalsIgnoreCase(targetState)) {
            processingStatus = "OUT_OF_ORDER_IGNORED";
            recordAuditEntry(tx.getTransactionReference(), "OUT_OF_ORDER_WEBHOOK", tx.getStatus(), tx.getStatus(),
                    principal.getUsername(), "FINANCIAL_WEBHOOK_OPERATOR", Map.of("eventType", request.getEventType()));
        }

        webhookEventRepository.save(FinancialWebhookEventEntity.builder()
                .eventId(eventId)
                .provider("RAZORPAY")
                .providerEventId(request.getProviderEventId())
                .eventType(request.getEventType())
                .signature(request.getSignature())
                .signatureStatus("VERIFIED")
                .payloadJson(request.getPayload())
                .processingStatus(processingStatus)
                .receivedAt(Instant.now())
                .processedAt(Instant.now())
                .build());
        return Map.of("status", processingStatus, "eventId", eventId, "eventType", request.getEventType());
    }

    private void requireFinancialWebhookOperator(UserPrincipal principal) {
        if (principal == null || !principal.isEnabled() || !principal.isAccountNonLocked()
                || !principal.isAccountNonExpired() || principal.getAuthorities() == null) {
            throw new AccessDeniedException("Financial webhook processing requires an active finance administrator");
        }
        Set<String> roles = principal.getAuthorities().stream()
                .map(authority -> authority.getAuthority()).collect(Collectors.toSet());
        if (roles.stream().anyMatch(Set.of("ROLE_AUDIT_ADMIN", "ROLE_SUPPORT_AUDITOR", "ROLE_SUPPORT_QUALITY_AUDITOR")::contains)
                || roles.stream().noneMatch(Set.of("ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_FINANCE_ADMIN", "ROLE_BILLING_ADMIN")::contains)) {
            throw new AccessDeniedException("Financial webhook processing requires an active finance administrator");
        }
    }

    private Map<String, Object> duplicateWebhookResult(FinancialWebhookEventEntity existing, ProcessWebhookRequest request) {
        if (!("PROCESSED".equals(existing.getProcessingStatus())
                || "OUT_OF_ORDER_IGNORED".equals(existing.getProcessingStatus()))
                || !Objects.equals(existing.getPayloadJson(), request.getPayload())
                || !Objects.equals(existing.getEventType(), request.getEventType())
                || !"RAZORPAY".equalsIgnoreCase(existing.getProvider())) {
            throw new AccessDeniedException("Webhook event identifier was reused with different content");
        }
        return Map.of("status", "DUPLICATE_IGNORED", "providerEventId", request.getProviderEventId());
    }

    private FinancialTransactionEntity resolveWebhookTransaction(String reference, String paymentId, String orderId) {
        FinancialTransactionEntity found = null;
        if (reference != null && !reference.isBlank()) {
            found = transactionRepository.lockForWebhookByReference(reference)
                    .orElseThrow(() -> new ResourceNotFoundException("Financial webhook transaction not found"));
        }
        if (paymentId != null && !paymentId.isBlank()) {
            Optional<FinancialTransactionEntity> byPayment = transactionRepository.lockForWebhookByPaymentId(paymentId);
            if (byPayment.isPresent()) {
                if (found != null && !Objects.equals(found.getId(), byPayment.get().getId()))
                    throw new AccessDeniedException("Conflicting webhook transaction identifiers");
                found = byPayment.get();
            }
        }
        if (orderId != null && !orderId.isBlank()) {
            Optional<FinancialTransactionEntity> byOrder = transactionRepository.lockForWebhookByOrderId(orderId);
            if (byOrder.isPresent()) {
                if (found != null && !Objects.equals(found.getId(), byOrder.get().getId()))
                    throw new AccessDeniedException("Conflicting webhook transaction identifiers");
                found = byOrder.get();
            }
        }
        if (found == null) throw new ResourceNotFoundException("Financial webhook transaction not found");
        return found;
    }

    @Override
    @Transactional
    public FinancialRefundOperationDto requestRefund(String transactionReference, RequestRefundRequest request, UserPrincipal principal) {
        checkAuditorMutationGuard(principal, "request refund");

        FinancialTransactionEntity tx = transactionRepository.findByTransactionReference(transactionReference)
                .orElseThrow(() -> new NoSuchElementException("Transaction not found: " + transactionReference));

        validateTenantAccess(tx.getCompanyId(), principal);

        if (!"CAPTURED".equalsIgnoreCase(tx.getStatus()) && !"PARTIALLY_REFUNDED".equalsIgnoreCase(tx.getStatus())) {
            throw new IllegalStateException("Refunds can only be requested for CAPTURED or PARTIALLY_REFUNDED transactions, current state: " + tx.getStatus());
        }

        BigDecimal refundAmt = request.getAmount().setScale(4, RoundingMode.HALF_EVEN);
        BigDecimal priorRefunded = tx.getRefundedAmount() != null ? tx.getRefundedAmount() : BigDecimal.ZERO;
        BigDecimal availableBalance = tx.getAmount().subtract(priorRefunded).setScale(4, RoundingMode.HALF_EVEN);

        if (refundAmt.compareTo(availableBalance) > 0) {
            throw new IllegalArgumentException("Requested refund amount [" + refundAmt + "] exceeds remaining refundable balance [" + availableBalance + "]");
        }

        String refundRef = "REF-" + Instant.now().toEpochMilli() + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

        FinancialRefundOperationEntity refundEntity = FinancialRefundOperationEntity.builder()
                .refundReference(refundRef)
                .transactionReference(transactionReference)
                .requestedAmount(refundAmt)
                .currency(tx.getCurrency())
                .reason(request.getReason())
                .status("REQUESTED")
                .requestedBy(getActorUsername(principal))
                .createdAt(Instant.now())
                .build();

        FinancialRefundOperationEntity saved = refundRepository.save(refundEntity);

        tx.setStatus("REFUND_PENDING");
        tx.setUpdatedAt(Instant.now());
        transactionRepository.save(tx);

        recordAuditEntry(transactionReference, "REFUND_REQUESTED", "CAPTURED", "REFUND_PENDING",
                getActorUsername(principal), getActorRole(principal), Map.of("refundReference", refundRef, "amount", refundAmt));

        return mapToRefundDto(saved);
    }

    @Override
    @Transactional
    public FinancialRefundOperationDto approveRefund(String transactionReference, String refundReference, ApproveRefundRequest request, UserPrincipal principal) {
        checkAuditorMutationGuard(principal, "approve refund");

        FinancialTransactionEntity tx = transactionRepository.findByTransactionReference(transactionReference)
                .orElseThrow(() -> new NoSuchElementException("Transaction not found: " + transactionReference));

        FinancialRefundOperationEntity refund = refundRepository.findByRefundReference(refundReference)
                .orElseThrow(() -> new NoSuchElementException("Refund operation not found: " + refundReference));

        validateTenantAccess(tx.getCompanyId(), principal);

        refund.setStatus("COMPLETED");
        refund.setApprovedBy(getActorUsername(principal));
        refund.setApprovedAt(Instant.now());
        refund.setCompletedAt(Instant.now());
        if (request != null && request.getProviderRefundId() != null) {
            refund.setProviderRefundId(request.getProviderRefundId());
        } else {
            refund.setProviderRefundId("rfnd_" + UUID.randomUUID().toString().substring(0, 12));
        }

        FinancialRefundOperationEntity updated = refundRepository.save(refund);

        BigDecimal previousRefunded = tx.getRefundedAmount() != null ? tx.getRefundedAmount() : BigDecimal.ZERO;
        BigDecimal newTotalRefunded = previousRefunded.add(refund.getRequestedAmount()).setScale(4, RoundingMode.HALF_EVEN);
        tx.setRefundedAmount(newTotalRefunded);

        String previousState = tx.getStatus();
        String newState = newTotalRefunded.compareTo(tx.getAmount()) >= 0 ? "REFUNDED" : "PARTIALLY_REFUNDED";
        tx.setStatus(newState);
        tx.setUpdatedAt(Instant.now());
        transactionRepository.save(tx);

        recordAuditEntry(transactionReference, "REFUND_APPROVED", previousState, newState,
                getActorUsername(principal), getActorRole(principal),
                Map.of("refundReference", refundReference, "amount", refund.getRequestedAmount(), "totalRefunded", newTotalRefunded));

        return mapToRefundDto(updated);
    }

    @Override
    public List<FinancialRefundOperationDto> getRefunds(String transactionReference, UserPrincipal principal) {
        FinancialTransactionEntity tx = transactionRepository.findByTransactionReference(transactionReference)
                .orElseThrow(() -> new NoSuchElementException("Transaction not found: " + transactionReference));
        validateTenantAccess(tx.getCompanyId(), principal);

        return refundRepository.findByTransactionReferenceOrderByCreatedAtDesc(transactionReference)
                .stream().map(this::mapToRefundDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public FinancialAdjustmentDto createAdjustment(String transactionReference, CreateFinancialAdjustmentRequest request, UserPrincipal principal) {
        checkAuditorMutationGuard(principal, "create financial adjustment");

        FinancialTransactionEntity tx = transactionRepository.findByTransactionReference(transactionReference)
                .orElseThrow(() -> new NoSuchElementException("Transaction not found: " + transactionReference));

        validateTenantAccess(tx.getCompanyId(), principal);

        if (request.getRationale() == null || request.getRationale().isBlank()) {
            throw new IllegalArgumentException("Adjustment rationale is required for audit governance");
        }

        BigDecimal adjAmount = request.getAmount().setScale(4, RoundingMode.HALF_EVEN);
        String adjRef = "ADJ-" + Instant.now().toEpochMilli() + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

        FinancialAdjustmentEntity entity = FinancialAdjustmentEntity.builder()
                .adjustmentReference(adjRef)
                .transactionReference(transactionReference)
                .adjustmentType(request.getAdjustmentType().toUpperCase())
                .amount(adjAmount)
                .currency(tx.getCurrency())
                .rationale(request.getRationale())
                .performedBy(getActorUsername(principal))
                .approvedBy(getActorUsername(principal))
                .createdAt(Instant.now())
                .build();

        FinancialAdjustmentEntity saved = adjustmentRepository.save(entity);

        recordAuditEntry(transactionReference, "FINANCIAL_ADJUSTMENT_CREATED", tx.getStatus(), tx.getStatus(),
                getActorUsername(principal), getActorRole(principal),
                Map.of("adjustmentReference", adjRef, "type", request.getAdjustmentType(), "amount", adjAmount, "rationale", request.getRationale()));

        return mapToAdjustmentDto(saved);
    }

    @Override
    public List<FinancialAdjustmentDto> getAdjustments(String transactionReference, UserPrincipal principal) {
        FinancialTransactionEntity tx = transactionRepository.findByTransactionReference(transactionReference)
                .orElseThrow(() -> new NoSuchElementException("Transaction not found: " + transactionReference));
        validateTenantAccess(tx.getCompanyId(), principal);

        return adjustmentRepository.findByTransactionReferenceOrderByCreatedAtDesc(transactionReference)
                .stream().map(this::mapToAdjustmentDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public FinancialReconciliationRunDto triggerReconciliation(TriggerReconciliationRequest request, UserPrincipal principal) {
        checkAuditorMutationGuard(principal, "trigger reconciliation run");

        String runRef = "REC-RUN-" + Instant.now().toEpochMilli() + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        Instant periodStart = request.getPeriodStart() != null ? request.getPeriodStart() : Instant.now().minus(Duration.ofDays(30));
        Instant periodEnd = request.getPeriodEnd() != null ? request.getPeriodEnd() : Instant.now();

        List<FinancialTransactionEntity> internalTxList = transactionRepository.findAllByOrderByCreatedAtDesc();

        Map<String, TriggerReconciliationRequest.ProviderTransactionItem> providerMap = new HashMap<>();
        if (request.getProviderItems() != null) {
            for (TriggerReconciliationRequest.ProviderTransactionItem item : request.getProviderItems()) {
                if (item.getTransactionReference() != null) {
                    providerMap.put(item.getTransactionReference(), item);
                } else if (item.getProviderTransactionId() != null) {
                    providerMap.put(item.getProviderTransactionId(), item);
                }
            }
        }

        int scanned = 0;
        int matched = 0;
        int discrepancies = 0;
        List<FinancialReconciliationRecordEntity> recordsToSave = new ArrayList<>();

        Set<String> processedProviderRefs = new HashSet<>();

        for (FinancialTransactionEntity internal : internalTxList) {
            scanned++;
            String txRef = internal.getTransactionReference();
            TriggerReconciliationRequest.ProviderTransactionItem providerItem = providerMap.get(txRef);
            if (providerItem == null && internal.getProviderPaymentId() != null) {
                providerItem = providerMap.get(internal.getProviderPaymentId());
            }

            String outcome;
            String details = null;

            if (providerItem != null) {
                processedProviderRefs.add(providerItem.getTransactionReference() != null ? providerItem.getTransactionReference() : providerItem.getProviderTransactionId());

                BigDecimal internalAmt = internal.getAmount().setScale(4, RoundingMode.HALF_EVEN);
                BigDecimal providerAmt = providerItem.getAmount() != null ? providerItem.getAmount().setScale(4, RoundingMode.HALF_EVEN) : null;

                if (providerAmt != null && internalAmt.compareTo(providerAmt) != 0) {
                    outcome = "AMOUNT_MISMATCH";
                    details = "Internal amount [" + internalAmt + "] does not match provider amount [" + providerAmt + "]";
                    discrepancies++;
                    internal.setReconciliationStatus("AMOUNT_MISMATCH");
                } else if (providerItem.getCurrency() != null && !internal.getCurrency().equalsIgnoreCase(providerItem.getCurrency())) {
                    outcome = "CURRENCY_MISMATCH";
                    details = "Internal currency [" + internal.getCurrency() + "] differs from provider currency [" + providerItem.getCurrency() + "]";
                    discrepancies++;
                    internal.setReconciliationStatus("CURRENCY_MISMATCH");
                } else if (providerItem.getStatus() != null && !internal.getStatus().equalsIgnoreCase(providerItem.getStatus())) {
                    outcome = "STATUS_MISMATCH";
                    details = "Internal status [" + internal.getStatus() + "] differs from provider status [" + providerItem.getStatus() + "]";
                    discrepancies++;
                    internal.setReconciliationStatus("STATUS_MISMATCH");
                } else {
                    outcome = "MATCHED";
                    matched++;
                    internal.setReconciliationStatus("MATCHED");
                }
            } else {
                if ("CAPTURED".equalsIgnoreCase(internal.getStatus())) {
                    outcome = "PROVIDER_RECORD_MISSING";
                    details = "Captured internal transaction not found in provider telemetry";
                    discrepancies++;
                    internal.setReconciliationStatus("PROVIDER_RECORD_MISSING");
                } else {
                    outcome = "PENDING_PROVIDER_CONFIRMATION";
                    matched++;
                    internal.setReconciliationStatus("PENDING_PROVIDER_CONFIRMATION");
                }
            }

            transactionRepository.save(internal);

            recordsToSave.add(FinancialReconciliationRecordEntity.builder()
                    .recordId("REC-REC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                    .runReference(runRef)
                    .transactionReference(internal.getTransactionReference())
                    .providerTransactionId(providerItem != null ? providerItem.getProviderTransactionId() : internal.getProviderPaymentId())
                    .internalAmount(internal.getAmount())
                    .providerAmount(providerItem != null ? providerItem.getAmount() : null)
                    .currency(internal.getCurrency())
                    .outcome(outcome)
                    .discrepancyDetails(details)
                    .resolutionStatus("MATCHED".equals(outcome) || "PENDING_PROVIDER_CONFIRMATION".equals(outcome) ? "RESOLVED" : "OPEN")
                    .createdAt(Instant.now())
                    .build());
        }

        // Check for orphaned provider items (INTERNAL_RECORD_MISSING)
        if (request.getProviderItems() != null) {
            for (TriggerReconciliationRequest.ProviderTransactionItem providerItem : request.getProviderItems()) {
                String key = providerItem.getTransactionReference() != null ? providerItem.getTransactionReference() : providerItem.getProviderTransactionId();
                if (!processedProviderRefs.contains(key)) {
                    scanned++;
                    discrepancies++;
                    recordsToSave.add(FinancialReconciliationRecordEntity.builder()
                            .recordId("REC-REC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                            .runReference(runRef)
                            .transactionReference(providerItem.getTransactionReference())
                            .providerTransactionId(providerItem.getProviderTransactionId())
                            .internalAmount(null)
                            .providerAmount(providerItem.getAmount())
                            .currency(providerItem.getCurrency() != null ? providerItem.getCurrency() : "INR")
                            .outcome("INTERNAL_RECORD_MISSING")
                            .discrepancyDetails("Provider record exists but has no corresponding internal transaction")
                            .resolutionStatus("OPEN")
                            .createdAt(Instant.now())
                            .build());
                }
            }
        }

        reconciliationRecordRepository.saveAll(recordsToSave);

        FinancialReconciliationRunEntity runEntity = FinancialReconciliationRunEntity.builder()
                .runReference(runRef)
                .provider(request.getProvider() != null ? request.getProvider().toUpperCase() : "RAZORPAY")
                .periodStart(periodStart)
                .periodEnd(periodEnd)
                .totalScanned(scanned)
                .matchedCount(matched)
                .discrepancyCount(discrepancies)
                .status("COMPLETED")
                .triggeredBy(getActorUsername(principal))
                .createdAt(Instant.now())
                .completedAt(Instant.now())
                .build();

        FinancialReconciliationRunEntity savedRun = reconciliationRunRepository.save(runEntity);

        return mapToRunDto(savedRun);
    }

    @Override
    public List<FinancialReconciliationRunDto> getReconciliationRuns(UserPrincipal principal) {
        return reconciliationRunRepository.findAllByOrderByCreatedAtDesc()
                .stream().map(this::mapToRunDto).collect(Collectors.toList());
    }

    @Override
    public List<FinancialReconciliationRecordDto> getReconciliationRecords(String runReference, String outcome, UserPrincipal principal) {
        List<FinancialReconciliationRecordEntity> records = reconciliationRecordRepository
                .findByRunReferenceOrderByCreatedAtDesc(runReference);

        if (outcome != null && !outcome.isBlank()) {
            records = records.stream().filter(r -> outcome.equalsIgnoreCase(r.getOutcome())).collect(Collectors.toList());
        }

        return records.stream().map(this::mapToRecordDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public FinancialReconciliationRecordDto resolveDiscrepancy(String recordId, ResolveDiscrepancyRequest request, UserPrincipal principal) {
        checkAuditorMutationGuard(principal, "resolve discrepancy");

        FinancialReconciliationRecordEntity record = reconciliationRecordRepository.findByRecordId(recordId)
                .orElseThrow(() -> new NoSuchElementException("Reconciliation record not found: " + recordId));

        record.setResolutionStatus("RESOLVED");
        record.setResolutionNotes(request.getResolutionNotes());
        record.setResolvedBy(getActorUsername(principal));
        record.setResolvedAt(Instant.now());
        if (request.getTargetOutcome() != null) {
            record.setOutcome(request.getTargetOutcome());
        }

        FinancialReconciliationRecordEntity updated = reconciliationRecordRepository.save(record);

        if (record.getTransactionReference() != null) {
            transactionRepository.findByTransactionReference(record.getTransactionReference()).ifPresent(tx -> {
                tx.setReconciliationStatus("RESOLVED");
                transactionRepository.save(tx);
                recordAuditEntry(tx.getTransactionReference(), "DISCREPANCY_RESOLVED", "DISCREPANCY", "RESOLVED",
                        getActorUsername(principal), getActorRole(principal),
                        Map.of("recordId", recordId, "resolutionNotes", request.getResolutionNotes()));
            });
        }

        return mapToRecordDto(updated);
    }

    @Override
    public List<FinancialAuditLedgerDto> getAuditLedger(String transactionReference, UserPrincipal principal) {
        FinancialTransactionEntity tx = transactionRepository.findByTransactionReference(transactionReference)
                .orElseThrow(() -> new NoSuchElementException("Transaction not found: " + transactionReference));
        validateTenantAccess(tx.getCompanyId(), principal);

        return auditLedgerRepository.findByTransactionReferenceOrderByCreatedAtDesc(transactionReference)
                .stream().map(this::mapToAuditDto).collect(Collectors.toList());
    }

    @Override
    public Map<String, Object> generateReconciliationReport(String runReference, UserPrincipal principal) {
        FinancialReconciliationRunEntity run = reconciliationRunRepository.findByRunReference(runReference)
                .orElseThrow(() -> new NoSuchElementException("Reconciliation run not found: " + runReference));

        List<FinancialReconciliationRecordEntity> records = reconciliationRecordRepository.findByRunReferenceOrderByCreatedAtDesc(runReference);

        Map<String, Long> outcomeCounts = records.stream()
                .collect(Collectors.groupingBy(FinancialReconciliationRecordEntity::getOutcome, Collectors.counting()));

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("runReference", run.getRunReference());
        report.put("provider", run.getProvider());
        report.put("periodStart", run.getPeriodStart().toString());
        report.put("periodEnd", run.getPeriodEnd().toString());
        report.put("totalScanned", run.getTotalScanned());
        report.put("matchedCount", run.getMatchedCount());
        report.put("discrepancyCount", run.getDiscrepancyCount());
        report.put("status", run.getStatus());
        report.put("outcomeBreakdown", outcomeCounts);
        report.put("discrepancies", records.stream().filter(r -> !"MATCHED".equals(r.getOutcome())).map(this::mapToRecordDto).collect(Collectors.toList()));
        report.put("generatedAt", Instant.now().toString());
        report.put("generatedBy", getActorUsername(principal));
        return report;
    }

    // Helper Methods

    private void recordAuditEntry(String txRef, String action, String prevState, String newState,
                                  String actor, String role, Map<String, Object> metadata) {
        String eventId = "AUD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String metaJson = serializePayload(metadata);
        String raw = eventId + ":" + txRef + ":" + action + ":" + prevState + ":" + newState + ":" + actor + ":" + Instant.now().toEpochMilli();
        String checksum = calculateSha256(raw);

        FinancialAuditLedgerEntity ledger = FinancialAuditLedgerEntity.builder()
                .eventId(eventId)
                .transactionReference(txRef)
                .action(action)
                .previousState(prevState)
                .newState(newState)
                .actor(actor)
                .actorRole(role)
                .sha256Checksum(checksum)
                .metadataJson(metaJson)
                .createdAt(Instant.now())
                .build();

        auditLedgerRepository.save(ledger);
    }

    private void validateStateTransition(String current, String target) {
        if (current.equalsIgnoreCase(target)) {
            return;
        }
        Set<String> validTargets = VALID_TRANSITIONS.get(current);
        if (validTargets == null || !validTargets.contains(target)) {
            throw new IllegalStateException("Illegal state transition from [" + current + "] to [" + target + "]");
        }
    }

    private boolean isRegressiveStateTransition(String current, String target) {
        if ("CAPTURED".equalsIgnoreCase(current) && ("CREATED".equalsIgnoreCase(target) || "INITIATED".equalsIgnoreCase(target) || "PENDING".equalsIgnoreCase(target))) {
            return true;
        }
        if ("REFUNDED".equalsIgnoreCase(current) && !"REQUIRES_REVIEW".equalsIgnoreCase(target)) {
            return true;
        }
        return false;
    }

    private String determineStateFromEventType(String eventType) {
        if (eventType == null) return null;
        return switch (eventType.toLowerCase(Locale.ROOT)) {
            case "payment.captured" -> "CAPTURED";
            case "payment.authorized" -> "AUTHORIZED";
            case "payment.failed" -> "FAILED";
            case "payment.cancelled" -> "CANCELLED";
            default -> null;
        };
    }

    private void checkAuditorMutationGuard(UserPrincipal principal, String operation) {
        if (isAuditorPrincipal(principal)) {
            log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied mutation operation [{}]",
                    getActorUsername(principal), operation);
            throw new AccessDeniedException("Auditor Zero-Mutation Guard: Read-only access enforced for auditors");
        }
    }

    private boolean isAuditorPrincipal(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) return false;
        boolean hasAuditor = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPPORT_AUDITOR") || a.getAuthority().equals("ROLE_SUPPORT_QUALITY_AUDITOR"));
        if (!hasAuditor) return false;
        boolean hasAdmin = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN") || a.getAuthority().equals("ROLE_ADMIN"));
        return !hasAdmin;
    }

    private boolean isCompanyScoped(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) return false;
        boolean isGlobal = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN") || a.getAuthority().equals("ROLE_ADMIN")
                        || a.getAuthority().equals("ROLE_SUPPORT_ADMIN") || a.getAuthority().equals("ROLE_SUPPORT_AUDITOR"));
        return !isGlobal;
    }

    private Long getPrincipalCompanyId(UserPrincipal principal) {
        Long tenantId = TenantContextHolder.getTenantId();
        if (tenantId != null) return tenantId;
        return 1L;
    }

    private void validateTenantAccess(Long companyId, UserPrincipal principal) {
        if (isCompanyScoped(principal)) {
            Long userCid = getPrincipalCompanyId(principal);
            if (companyId != null && !Objects.equals(companyId, userCid)) {
                throw new AccessDeniedException("Tenant isolation violation: cannot access transaction belonging to another company");
            }
        }
    }

    private String getActorUsername(UserPrincipal principal) {
        return principal != null ? principal.getUsername() : "SYSTEM";
    }

    private String getActorRole(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null || principal.getAuthorities().isEmpty()) {
            return "ROLE_SYSTEM";
        }
        return principal.getAuthorities().iterator().next().getAuthority();
    }

    private String serializePayload(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return "{}";
        }
    }

    private String calculateSha256(String data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }

    private boolean verifyHmacSha256(String payload, String signature, String secret) {
        if (signature == null || !signature.matches("(?i)[0-9a-f]{64}")) return false;
        try {
            Mac hmac = Mac.getInstance("HmacSHA256");
            SecretKeySpec secretKey = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            hmac.init(secretKey);
            byte[] hash = hmac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return MessageDigest.isEqual(hexString.toString().getBytes(StandardCharsets.US_ASCII),
                    signature.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.US_ASCII));
        } catch (Exception e) {
            log.warn("HMAC verification failed: {}", e.getMessage());
            return false;
        }
    }

    private FinancialTransactionDto mapToDto(FinancialTransactionEntity entity) {
        return FinancialTransactionDto.builder()
                .id(entity.getId())
                .transactionReference(entity.getTransactionReference())
                .businessOperationId(entity.getBusinessOperationId())
                .userId(entity.getUserId())
                .companyId(entity.getCompanyId())
                .subscriptionReference(entity.getSubscriptionReference())
                .provider(entity.getProvider())
                .providerOrderId(entity.getProviderOrderId())
                .providerPaymentId(entity.getProviderPaymentId())
                .amount(entity.getAmount())
                .currency(entity.getCurrency())
                .transactionType(entity.getTransactionType())
                .status(entity.getStatus())
                .reconciliationStatus(entity.getReconciliationStatus())
                .idempotencyKey(entity.getIdempotencyKey())
                .refundedAmount(entity.getRefundedAmount())
                .failureReason(entity.getFailureReason())
                .entitlementApplied(entity.getEntitlementApplied())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .completedAt(entity.getCompletedAt())
                .build();
    }

    private FinancialRefundOperationDto mapToRefundDto(FinancialRefundOperationEntity entity) {
        return FinancialRefundOperationDto.builder()
                .id(entity.getId())
                .refundReference(entity.getRefundReference())
                .transactionReference(entity.getTransactionReference())
                .requestedAmount(entity.getRequestedAmount())
                .currency(entity.getCurrency())
                .reason(entity.getReason())
                .providerRefundId(entity.getProviderRefundId())
                .status(entity.getStatus())
                .requestedBy(entity.getRequestedBy())
                .approvedBy(entity.getApprovedBy())
                .approvedAt(entity.getApprovedAt())
                .createdAt(entity.getCreatedAt())
                .completedAt(entity.getCompletedAt())
                .build();
    }

    private FinancialAdjustmentDto mapToAdjustmentDto(FinancialAdjustmentEntity entity) {
        return FinancialAdjustmentDto.builder()
                .id(entity.getId())
                .adjustmentReference(entity.getAdjustmentReference())
                .transactionReference(entity.getTransactionReference())
                .adjustmentType(entity.getAdjustmentType())
                .amount(entity.getAmount())
                .currency(entity.getCurrency())
                .rationale(entity.getRationale())
                .performedBy(entity.getPerformedBy())
                .approvedBy(entity.getApprovedBy())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private FinancialReconciliationRunDto mapToRunDto(FinancialReconciliationRunEntity entity) {
        return FinancialReconciliationRunDto.builder()
                .id(entity.getId())
                .runReference(entity.getRunReference())
                .provider(entity.getProvider())
                .periodStart(entity.getPeriodStart())
                .periodEnd(entity.getPeriodEnd())
                .totalScanned(entity.getTotalScanned())
                .matchedCount(entity.getMatchedCount())
                .discrepancyCount(entity.getDiscrepancyCount())
                .status(entity.getStatus())
                .triggeredBy(entity.getTriggeredBy())
                .createdAt(entity.getCreatedAt())
                .completedAt(entity.getCompletedAt())
                .build();
    }

    private FinancialReconciliationRecordDto mapToRecordDto(FinancialReconciliationRecordEntity entity) {
        return FinancialReconciliationRecordDto.builder()
                .id(entity.getId())
                .recordId(entity.getRecordId())
                .runReference(entity.getRunReference())
                .transactionReference(entity.getTransactionReference())
                .providerTransactionId(entity.getProviderTransactionId())
                .internalAmount(entity.getInternalAmount())
                .providerAmount(entity.getProviderAmount())
                .currency(entity.getCurrency())
                .outcome(entity.getOutcome())
                .discrepancyDetails(entity.getDiscrepancyDetails())
                .resolutionStatus(entity.getResolutionStatus())
                .resolutionNotes(entity.getResolutionNotes())
                .resolvedBy(entity.getResolvedBy())
                .resolvedAt(entity.getResolvedAt())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private FinancialAuditLedgerDto mapToAuditDto(FinancialAuditLedgerEntity entity) {
        return FinancialAuditLedgerDto.builder()
                .id(entity.getId())
                .eventId(entity.getEventId())
                .transactionReference(entity.getTransactionReference())
                .action(entity.getAction())
                .previousState(entity.getPreviousState())
                .newState(entity.getNewState())
                .actor(entity.getActor())
                .actorRole(entity.getActorRole())
                .sha256Checksum(entity.getSha256Checksum())
                .metadataJson(entity.getMetadataJson())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private FinancialCatalogDto buildFallbackCatalog() {
        return FinancialCatalogDto.builder()
                .system("HirrApp Ultimate Enterprise Support Platform")
                .phase(26)
                .module(FinancialCatalogDto.ModuleMeta.builder()
                        .id(128)
                        .code("MODULE-128")
                        .name("Financial Transaction Integrity, Idempotency & Reconciliation Management")
                        .canonicalTitle("Financial Transaction Integrity, Idempotency & Reconciliation Management")
                        .phase(26)
                        .phaseName("Continuous Compliance, Automated Auditing & Enterprise Governance")
                        .status("ACTIVE")
                        .version("1.0.0")
                        .build())
                .governance(FinancialCatalogDto.GovernanceMeta.builder()
                        .architecturePattern("MODULAR_MONOLITH")
                        .runtime("Java 21 LTS / Spring Boot 3.x")
                        .persistence("PostgreSQL 16 with Flyway migrations")
                        .financialEngine("Exact-Precision Monetary Modeling, Multi-Tier Idempotency & Provider Reconciliation Engine")
                        .supportedCurrencies(List.of("INR", "USD", "EUR", "GBP", "SGD"))
                        .paymentLifecycleStates(List.of("CREATED", "INITIATED", "PENDING", "AUTHORIZED", "CAPTURED", "FAILED", "CANCELLED", "REFUND_PENDING", "PARTIALLY_REFUNDED", "REFUNDED", "REQUIRES_REVIEW"))
                        .reconciliationOutcomes(List.of("MATCHED", "INTERNAL_RECORD_MISSING", "PROVIDER_RECORD_MISSING", "AMOUNT_MISMATCH", "CURRENCY_MISMATCH", "STATUS_MISMATCH", "REFUND_MISMATCH", "DUPLICATE_REFERENCE", "PENDING_PROVIDER_CONFIRMATION", "MANUAL_REVIEW_REQUIRED", "RESOLVED"))
                        .refundStatuses(List.of("REQUESTED", "APPROVED", "PENDING_PROVIDER", "COMPLETED", "REJECTED", "FAILED"))
                        .build())
                .build();
    }
}
