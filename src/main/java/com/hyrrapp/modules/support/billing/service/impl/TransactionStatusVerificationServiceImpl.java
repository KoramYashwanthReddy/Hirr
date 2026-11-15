package com.hyrrapp.modules.support.billing.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.PaymentTransactionEntity;
import com.hyrrapp.modules.billing.entity.TransactionStatus;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.billing.webhook.BillingWebhookEventEntity;
import com.hyrrapp.modules.billing.webhook.BillingWebhookEventRepository;
import com.hyrrapp.modules.billing.webhook.WebhookProcessingStatus;
import com.hyrrapp.modules.support.billing.dto.TransactionStatusVerificationDto;
import com.hyrrapp.modules.support.billing.service.TransactionStatusVerificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class TransactionStatusVerificationServiceImpl implements TransactionStatusVerificationService {

    private final PaymentTransactionRepository paymentTransactionRepository;
    private final BillingWebhookEventRepository webhookEventRepository;

    @Override
    @Transactional
    public TransactionStatusVerificationDto verifyTransactionStatus(Long transactionId, UserPrincipal principal) {
        checkAuditorMutation(principal);

        PaymentTransactionEntity tx = paymentTransactionRepository.findById(transactionId)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found: " + transactionId));

        String internalStatus = tx.getStatus() != null ? tx.getStatus().name() : "PENDING";
        String providerStatus = resolveProviderStatus(tx);

        boolean matched = internalStatus.equalsIgnoreCase(providerStatus);
        String discrepancyType = "NONE";
        String discrepancyDetails = "Internal status and provider records are aligned.";
        String recommendedAction = "No action needed.";

        if (!matched) {
            if ("PENDING".equalsIgnoreCase(internalStatus) && "SUCCEEDED".equalsIgnoreCase(providerStatus)) {
                discrepancyType = "INTERNAL_PENDING_EXTERNAL_SUCCESS";
                discrepancyDetails = "Payment was captured by gateway but internal transaction remained PENDING (callback delayed or missing).";
                recommendedAction = "Coordinate with finance operations or trigger authorized transaction reconciliation.";
            } else if ("SUCCEEDED".equalsIgnoreCase(internalStatus) && ("FAILED".equalsIgnoreCase(providerStatus) || "CANCELED".equalsIgnoreCase(providerStatus))) {
                discrepancyType = "INTERNAL_SUCCESS_EXTERNAL_FAILED";
                discrepancyDetails = "Internal record marked as SUCCEEDED but provider gateway indicates failure or cancellation.";
                recommendedAction = "Investigate potential ledger mismatch and escalate to Payment Engineering.";
            } else {
                discrepancyType = "STATUS_MISMATCH";
                discrepancyDetails = "Internal status (" + internalStatus + ") differs from provider status (" + providerStatus + ").";
                recommendedAction = "Verify gateway settlement report.";
            }
        }

        // Update verification audit on transaction record
        tx.setLastStatusCheckAt(LocalDateTime.now());
        tx.setVerifiedAt(LocalDateTime.now());
        tx.setVerifiedBy(principal != null ? principal.getUsername() : "SYSTEM");
        tx.setVerificationOutcome(matched ? "VERIFIED_MATCH" : "DISCREPANCY_DETECTED");
        tx.setVerificationMethod("PROVIDER_EVIDENCE_RECONCILIATION");
        tx.setVerificationDiscrepancy(discrepancyType);
        paymentTransactionRepository.save(tx);

        return TransactionStatusVerificationDto.builder()
                .transactionId(tx.getId())
                .transactionNo(tx.getTransactionNo())
                .internalStatus(internalStatus)
                .providerStatus(providerStatus)
                .providerOrderId(tx.getProviderOrderId())
                .providerPaymentId(tx.getProviderPaymentId())
                .statusMatched(matched)
                .discrepancyType(discrepancyType)
                .discrepancyDetails(discrepancyDetails)
                .lastCheckedAt(tx.getLastStatusCheckAt())
                .verifiedAt(tx.getVerifiedAt())
                .verifiedBy(tx.getVerifiedBy())
                .recommendedAction(recommendedAction)
                .build();
    }

    private String resolveProviderStatus(PaymentTransactionEntity tx) {
        // 1. Check if an authoritative webhook event processed for this provider payment ID
        if (tx.getProviderPaymentId() != null && !tx.getProviderPaymentId().isBlank()) {
            List<BillingWebhookEventEntity> events = webhookEventRepository.findTop50ByOrderByCreatedAtDesc();
            for (BillingWebhookEventEntity event : events) {
                if (tx.getProviderPaymentId().equalsIgnoreCase(event.getProviderPaymentId()) ||
                        (tx.getProviderOrderId() != null && tx.getProviderOrderId().equalsIgnoreCase(event.getProviderOrderId()))) {
                    if (event.getStatus() == WebhookProcessingStatus.PROCESSED) {
                        String eventType = event.getEventType() != null ? event.getEventType().toLowerCase() : "";
                        if (eventType.contains("captured") || eventType.contains("success") || eventType.contains("paid")) {
                            return "SUCCEEDED";
                        } else if (eventType.contains("failed") || eventType.contains("declined")) {
                            return "FAILED";
                        }
                    }
                }
            }
        }

        // 2. Check provider payment ID presence and failure code
        if (tx.getProviderPaymentId() != null && !tx.getProviderPaymentId().isBlank() && tx.getFailureCode() == null) {
            return "SUCCEEDED";
        }
        if (tx.getFailureCode() != null && !tx.getFailureCode().isBlank()) {
            return "FAILED";
        }

        return tx.getStatus() != null ? tx.getStatus().name() : "PENDING";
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
                log.warn("Auditor Zero-Mutation Guard: Auditor attempted transaction verification mutation");
                throw new AccessDeniedException("Auditor Zero-Mutation Guard: Read-only auditor cannot trigger transaction verification");
            }
        }
    }
}
