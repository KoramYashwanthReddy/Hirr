package com.hyrrapp.modules.billing.invoice.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.billing.dto.invoice.InvoiceDeliveryAttemptDto;
import com.hyrrapp.modules.billing.dto.invoice.InvoiceDeliveryResponseDto;
import com.hyrrapp.modules.billing.dto.invoice.InvoiceResendRequestDto;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.InvoiceDeliveryAttemptRepository;
import com.hyrrapp.modules.billing.repository.InvoiceDeliveryRepository;
import com.hyrrapp.modules.billing.repository.InvoiceRepository;
import com.hyrrapp.modules.billing.service.BillingSecurityAuditService;
import com.hyrrapp.modules.email.dto.EmailResponse;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class InvoiceDocumentDeliveryServiceImpl implements InvoiceDocumentDeliveryService {

    private final InvoiceRepository invoiceRepository;
    private final InvoiceDeliveryRepository deliveryRepository;
    private final InvoiceDeliveryAttemptRepository attemptRepository;
    private final EmailCommunicationService emailCommunicationService;

    @Autowired(required = false)
    private BillingSecurityAuditService auditService;

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Override
    @Transactional
    public InvoiceDeliveryEntity queueInvoiceDelivery(
            InvoiceEntity invoice,
            InvoiceDocumentEntity document,
            InvoiceDeliveryTriggerType triggerType,
            String actorEmail
    ) {
        if (invoice == null) {
            throw new IllegalArgumentException("Invoice cannot be null");
        }

        Long docId = document != null ? document.getId() : null;
        String idempotencyKey = triggerType == InvoiceDeliveryTriggerType.AUTOMATIC
                ? "INV_DELIV_AUTO_" + invoice.getId() + "_" + docId
                : "INV_DELIV_RESEND_" + invoice.getId() + "_" + System.currentTimeMillis();

        // Check if automatic delivery was already queued
        if (triggerType == InvoiceDeliveryTriggerType.AUTOMATIC) {
            Optional<InvoiceDeliveryEntity> existing = deliveryRepository.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                log.info("Automatic delivery already queued for invoice {}: {}", invoice.getInvoiceNumber(), idempotencyKey);
                return existing.get();
            }
        }

        String recipientEmail = invoice.getCustomerEmail() != null ? invoice.getCustomerEmail().trim() : "billing@hyrrapp.com";
        String recipientName = invoice.getCustomerName() != null ? invoice.getCustomerName().trim() : "Valued Customer";

        InvoiceDeliveryEntity delivery = InvoiceDeliveryEntity.builder()
                .invoiceId(invoice.getId())
                .documentId(docId)
                .recipientEmail(recipientEmail)
                .recipientName(recipientName)
                .deliveryChannel(InvoiceDeliveryChannel.EMAIL_LINK)
                .deliveryStatus(InvoiceDeliveryStatus.QUEUED)
                .attemptCount(0)
                .maxAttempts(3)
                .nextAttemptAt(LocalDateTime.now())
                .idempotencyKey(idempotencyKey)
                .triggerType(triggerType)
                .triggeredBy(actorEmail != null ? actorEmail : "SYSTEM")
                .failureClassification(InvoiceDeliveryFailureClassification.NONE)
                .build();

        delivery = deliveryRepository.saveAndFlush(delivery);
        log.info("Queued delivery operation {} for invoice {}", delivery.getId(), invoice.getInvoiceNumber());

        // Process immediately for low latency delivery
        try {
            return processDeliveryAttempt(delivery.getId());
        } catch (Exception e) {
            log.warn("Immediate delivery execution deferred to scheduler: {}", e.getMessage());
            return delivery;
        }
    }

    @Override
    @Transactional
    public InvoiceDeliveryEntity processDeliveryAttempt(Long deliveryId) {
        InvoiceDeliveryEntity delivery = deliveryRepository.findById(deliveryId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery record not found: " + deliveryId));

        if (delivery.getDeliveryStatus() == InvoiceDeliveryStatus.SENT
                || delivery.getDeliveryStatus() == InvoiceDeliveryStatus.DELIVERED) {
            log.info("Delivery {} already succeeded; skipping duplicate attempt", deliveryId);
            return delivery;
        }

        Long invoiceId = delivery.getInvoiceId();
        InvoiceEntity invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + invoiceId));

        delivery.setAttemptCount(delivery.getAttemptCount() + 1);
        delivery.setLastAttemptAt(LocalDateTime.now());
        delivery.setDeliveryStatus(InvoiceDeliveryStatus.SENDING);
        delivery = deliveryRepository.saveAndFlush(delivery);

        long startTime = System.currentTimeMillis();
        int attemptNum = delivery.getAttemptCount();

        try {
            Map<String, Object> vars = new HashMap<>();
            vars.put("invoice_number", invoice.getInvoiceNumber());
            vars.put("customer_name", delivery.getRecipientName());
            vars.put("recipientName", delivery.getRecipientName());
            vars.put("amount", formatAmount(invoice.getTotalAmount()));
            vars.put("currency", invoice.getCurrency() != null ? invoice.getCurrency() : "INR");
            vars.put("invoice_date", invoice.getInvoiceDate() != null ? invoice.getInvoiceDate().format(DATE_FMT) : "N/A");
            vars.put("due_date", invoice.getDueDate() != null ? invoice.getDueDate().format(DATE_FMT) : "N/A");
            vars.put("payment_status", invoice.getPaymentStatus() != null ? invoice.getPaymentStatus() : "PAID");
            vars.put("plan_name", "HirrApp Enterprise Subscription");
            vars.put("download_url", "/api/v1/billing/customer/invoices/" + invoice.getId() + "/download");
            vars.put("support_email", "billing@hyrrapp.com");

            SendEmailRequest emailReq = SendEmailRequest.builder()
                    .userId(invoice.getUserId())
                    .recipientEmail(delivery.getRecipientEmail())
                    .recipientName(delivery.getRecipientName())
                    .emailType(EmailType.INVOICE_ISSUED)
                    .subject("Official Invoice: " + invoice.getInvoiceNumber() + " — HirrApp")
                    .templateVariables(vars)
                    .relatedResourceType("INVOICE")
                    .relatedResourceId(invoice.getId())
                    .idempotencyKey("INV_DELIV_EMAIL_" + delivery.getId() + "_ATT_" + attemptNum)
                    .build();

            EmailResponse emailResp = emailCommunicationService.sendEmail(emailReq);
            long latency = System.currentTimeMillis() - startTime;

            delivery.setDeliveryStatus(InvoiceDeliveryStatus.SENT);
            delivery.setSentAt(LocalDateTime.now());
            delivery.setFailureReason(null);
            delivery.setFailureClassification(InvoiceDeliveryFailureClassification.NONE);
            delivery.setNextAttemptAt(null);
            delivery.setProviderMessageId(emailResp != null && emailResp.getId() != null ? "EMAIL-" + emailResp.getId() : "MSG-" + UUID.randomUUID());
            delivery = deliveryRepository.save(delivery);

            // Record successful attempt
            attemptRepository.save(InvoiceDeliveryAttemptEntity.builder()
                    .deliveryId(delivery.getId())
                    .attemptNumber(attemptNum)
                    .status("SUCCESS")
                    .providerMessageId(delivery.getProviderMessageId())
                    .latencyMs(latency)
                    .build());

            recordAudit(delivery.getTriggeredBy(), "INVOICE_DOCUMENT_DELIVERY_SENT", invoice.getId().toString(), "SUCCESS",
                    "Invoice email sent successfully to " + delivery.getRecipientEmail(), null);

            log.info("Invoice delivery {} succeeded on attempt {}", delivery.getId(), attemptNum);
            return delivery;
        } catch (Exception ex) {
            long latency = System.currentTimeMillis() - startTime;
            log.error("Delivery attempt {} failed for delivery ID {}: {}", attemptNum, delivery.getId(), ex.getMessage(), ex);

            InvoiceDeliveryFailureClassification classification = classifyFailure(ex.getMessage());
            delivery.setFailureReason(ex.getMessage());
            delivery.setFailureClassification(classification);

            boolean retryable = attemptNum < delivery.getMaxAttempts()
                    && classification != InvoiceDeliveryFailureClassification.INVALID_RECIPIENT
                    && classification != InvoiceDeliveryFailureClassification.PERMANENT_CONFIGURATION;

            if (retryable) {
                int delayMinutes = (int) Math.pow(2, attemptNum) * 3; // 6min, 12min
                delivery.setDeliveryStatus(InvoiceDeliveryStatus.RETRY_PENDING);
                delivery.setNextAttemptAt(LocalDateTime.now().plusMinutes(delayMinutes));

                attemptRepository.save(InvoiceDeliveryAttemptEntity.builder()
                        .deliveryId(delivery.getId())
                        .attemptNumber(attemptNum)
                        .status("RETRY_SCHEDULED")
                        .errorMessage(ex.getMessage())
                        .failureClassification(classification)
                        .latencyMs(latency)
                        .build());

                recordAudit(delivery.getTriggeredBy(), "INVOICE_DOCUMENT_DELIVERY_RETRIED", invoice.getId().toString(), "WARNING",
                        "Delivery failed (attempt " + attemptNum + "); scheduled retry in " + delayMinutes + " minutes", ex.getMessage());
            } else {
                delivery.setDeliveryStatus(InvoiceDeliveryStatus.FAILED);
                delivery.setNextAttemptAt(null);

                attemptRepository.save(InvoiceDeliveryAttemptEntity.builder()
                        .deliveryId(delivery.getId())
                        .attemptNumber(attemptNum)
                        .status("FAILURE")
                        .errorMessage(ex.getMessage())
                        .failureClassification(classification)
                        .latencyMs(latency)
                        .build());

                recordAudit(delivery.getTriggeredBy(), "INVOICE_DOCUMENT_DELIVERY_FAILED", invoice.getId().toString(), "FAILURE",
                        "Invoice delivery failed permanently after " + attemptNum + " attempts", ex.getMessage());
            }

            return deliveryRepository.save(delivery);
        }
    }

    @Override
    @Transactional
    public InvoiceDeliveryResponseDto resendInvoice(Long invoiceId, InvoiceResendRequestDto request, String actorEmail, boolean isSuperAdmin) {
        InvoiceEntity invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + invoiceId));

        if (invoice.getStatus() == InvoiceStatus.VOID) {
            throw new BadRequestException("Cannot resend a voided invoice");
        }

        // Rate limiting: non-superadmins are limited to 3 resends per hour per invoice
        if (!isSuperAdmin) {
            List<InvoiceDeliveryEntity> recent = deliveryRepository.findByInvoiceIdOrderByCreatedAtDesc(invoiceId);
            LocalDateTime oneHourAgo = LocalDateTime.now().minusHours(1);
            long resendsLastHour = recent.stream()
                    .filter(d -> d.getTriggerType() == InvoiceDeliveryTriggerType.MANUAL_RESEND && d.getCreatedAt().isAfter(oneHourAgo))
                    .count();

            if (resendsLastHour >= 3) {
                throw new BadRequestException("Rate limit exceeded: maximum 3 invoice resend requests permitted per hour.");
            }
        }

        String targetEmail = (request != null && request.getRecipientEmail() != null && !request.getRecipientEmail().isBlank() && isSuperAdmin)
                ? request.getRecipientEmail().trim()
                : (invoice.getCustomerEmail() != null ? invoice.getCustomerEmail() : "billing@hyrrapp.com");

        String idempotencyKey = "INV_DELIV_RESEND_" + invoiceId + "_" + System.currentTimeMillis();

        InvoiceDeliveryEntity delivery = InvoiceDeliveryEntity.builder()
                .invoiceId(invoiceId)
                .recipientEmail(targetEmail)
                .recipientName(invoice.getCustomerName() != null ? invoice.getCustomerName() : "Valued Customer")
                .deliveryChannel(request != null && request.getDeliveryChannel() != null ? request.getDeliveryChannel() : InvoiceDeliveryChannel.EMAIL_LINK)
                .deliveryStatus(InvoiceDeliveryStatus.QUEUED)
                .attemptCount(0)
                .maxAttempts(3)
                .nextAttemptAt(LocalDateTime.now())
                .idempotencyKey(idempotencyKey)
                .triggerType(InvoiceDeliveryTriggerType.MANUAL_RESEND)
                .triggeredBy(actorEmail != null ? actorEmail : "USER")
                .failureClassification(InvoiceDeliveryFailureClassification.NONE)
                .build();

        delivery = deliveryRepository.saveAndFlush(delivery);
        delivery = processDeliveryAttempt(delivery.getId());

        recordAudit(actorEmail, "INVOICE_DOCUMENT_RESENT", invoiceId.toString(), "SUCCESS",
                "Manual invoice notification requested by " + actorEmail + " to " + targetEmail, request != null ? request.getReason() : null);

        return toResponseDto(delivery, invoice.getInvoiceNumber());
    }

    @Override
    @Transactional
    public Map<String, Object> processPendingRetries() {
        LocalDateTime now = LocalDateTime.now();
        List<InvoiceDeliveryEntity> pending = deliveryRepository.findByDeliveryStatusAndNextAttemptAtLessThanEqual(
                InvoiceDeliveryStatus.RETRY_PENDING, now, Pageable.ofSize(25)
        );

        int attempted = 0;
        int succeeded = 0;
        int failed = 0;

        for (InvoiceDeliveryEntity delivery : pending) {
            attempted++;
            try {
                InvoiceDeliveryEntity updated = processDeliveryAttempt(delivery.getId());
                if (updated.getDeliveryStatus() == InvoiceDeliveryStatus.SENT) {
                    succeeded++;
                } else if (updated.getDeliveryStatus() == InvoiceDeliveryStatus.FAILED) {
                    failed++;
                }
            } catch (Exception e) {
                log.error("Exception executing retry for delivery {}: {}", delivery.getId(), e.getMessage());
                failed++;
            }
        }

        log.info("Invoice delivery retry sweep completed. Attempted: {}, Succeeded: {}, Failed: {}", attempted, succeeded, failed);
        return Map.of("attempted", attempted, "succeeded", succeeded, "failed", failed);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InvoiceDeliveryResponseDto> getDeliveryHistory(Long invoiceId) {
        InvoiceEntity invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + invoiceId));

        return deliveryRepository.findByInvoiceIdOrderByCreatedAtDesc(invoiceId).stream()
                .map(d -> toResponseDto(d, invoice.getInvoiceNumber()))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public InvoiceDeliveryResponseDto getLatestDelivery(Long invoiceId) {
        InvoiceEntity invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + invoiceId));

        return deliveryRepository.findTopByInvoiceIdOrderByCreatedAtDesc(invoiceId)
                .map(d -> toResponseDto(d, invoice.getInvoiceNumber()))
                .orElse(null);
    }

    private InvoiceDeliveryResponseDto toResponseDto(InvoiceDeliveryEntity entity, String invoiceNumber) {
        if (entity == null) return null;

        List<InvoiceDeliveryAttemptDto> attempts = attemptRepository.findByDeliveryIdOrderByAttemptNumberAsc(entity.getId()).stream()
                .map(att -> InvoiceDeliveryAttemptDto.builder()
                        .id(att.getId())
                        .deliveryId(att.getDeliveryId())
                        .attemptNumber(att.getAttemptNumber())
                        .attemptedAt(att.getAttemptedAt())
                        .status(att.getStatus())
                        .errorMessage(att.getErrorMessage())
                        .failureClassification(att.getFailureClassification())
                        .providerResponseCode(att.getProviderResponseCode())
                        .providerMessageId(att.getProviderMessageId())
                        .latencyMs(att.getLatencyMs())
                        .build())
                .collect(Collectors.toList());

        return InvoiceDeliveryResponseDto.builder()
                .id(entity.getId())
                .invoiceId(entity.getInvoiceId())
                .invoiceNumber(invoiceNumber)
                .documentId(entity.getDocumentId())
                .recipientEmail(entity.getRecipientEmail())
                .recipientName(entity.getRecipientName())
                .deliveryChannel(entity.getDeliveryChannel())
                .deliveryStatus(entity.getDeliveryStatus())
                .attemptCount(entity.getAttemptCount())
                .maxAttempts(entity.getMaxAttempts())
                .nextAttemptAt(entity.getNextAttemptAt())
                .lastAttemptAt(entity.getLastAttemptAt())
                .sentAt(entity.getSentAt())
                .deliveredAt(entity.getDeliveredAt())
                .failureReason(entity.getFailureReason())
                .failureClassification(entity.getFailureClassification())
                .providerMessageId(entity.getProviderMessageId())
                .triggerType(entity.getTriggerType())
                .triggeredBy(entity.getTriggeredBy())
                .createdAt(entity.getCreatedAt())
                .attempts(attempts)
                .build();
    }

    private InvoiceDeliveryFailureClassification classifyFailure(String error) {
        if (error == null) return InvoiceDeliveryFailureClassification.NONE;
        String lower = error.toLowerCase();
        if (lower.contains("timeout") || lower.contains("connection") || lower.contains("refused") || lower.contains("socket")) {
            return InvoiceDeliveryFailureClassification.TRANSIENT_NETWORK;
        }
        if (lower.contains("recipient") || lower.contains("invalid email") || lower.contains("address")) {
            return InvoiceDeliveryFailureClassification.INVALID_RECIPIENT;
        }
        if (lower.contains("rate limit") || lower.contains("too many requests") || lower.contains("429")) {
            return InvoiceDeliveryFailureClassification.RATE_LIMIT_EXCEEDED;
        }
        if (lower.contains("storage") || lower.contains("file not found")) {
            return InvoiceDeliveryFailureClassification.STORAGE_UNAVAILABLE;
        }
        if (lower.contains("template") || lower.contains("syntax")) {
            return InvoiceDeliveryFailureClassification.TEMPLATE_ERROR;
        }
        return InvoiceDeliveryFailureClassification.PERMANENT_CONFIGURATION;
    }

    private String formatAmount(BigDecimal amount) {
        if (amount == null) return "0.00";
        return String.format("%,.2f", amount);
    }

    private void recordAudit(String actor, String action, String targetId, String outcome, String summary, String reason) {
        if (auditService != null) {
            try {
                auditService.recordAuditEvent(
                        actor != null ? actor : "SYSTEM",
                        "BILLING_SERVICE",
                        action,
                        "InvoiceDelivery",
                        targetId,
                        outcome,
                        "INFO",
                        summary,
                        reason,
                        "127.0.0.1",
                        UUID.randomUUID().toString(),
                        "{}"
                );
            } catch (Exception e) {
                log.warn("Failed to write audit log for {}: {}", action, e.getMessage());
            }
        }
    }
}
