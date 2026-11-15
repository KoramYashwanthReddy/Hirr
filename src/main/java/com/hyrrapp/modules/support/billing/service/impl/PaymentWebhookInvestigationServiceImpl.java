package com.hyrrapp.modules.support.billing.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.PaymentTransactionEntity;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.billing.webhook.BillingWebhookEventEntity;
import com.hyrrapp.modules.billing.webhook.BillingWebhookEventRepository;
import com.hyrrapp.modules.support.billing.dto.PaymentWebhookEventDto;
import com.hyrrapp.modules.support.billing.sanitizer.BillingSecretSanitizer;
import com.hyrrapp.modules.support.billing.service.PaymentWebhookInvestigationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentWebhookInvestigationServiceImpl implements PaymentWebhookInvestigationService {

    private final BillingWebhookEventRepository webhookEventRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final BillingSecretSanitizer secretSanitizer;

    @Override
    @Transactional(readOnly = true)
    public List<PaymentWebhookEventDto> getWebhooksForTransaction(Long transactionId, UserPrincipal principal) {
        PaymentTransactionEntity tx = paymentTransactionRepository.findById(transactionId)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found: " + transactionId));

        List<BillingWebhookEventEntity> allRecent = webhookEventRepository.findTop50ByOrderByCreatedAtDesc();
        List<PaymentWebhookEventDto> matches = new ArrayList<>();

        for (BillingWebhookEventEntity event : allRecent) {
            boolean matchPaymentId = tx.getProviderPaymentId() != null &&
                    tx.getProviderPaymentId().equalsIgnoreCase(event.getProviderPaymentId());
            boolean matchOrderId = tx.getProviderOrderId() != null &&
                    tx.getProviderOrderId().equalsIgnoreCase(event.getProviderOrderId());

            if (matchPaymentId || matchOrderId) {
                matches.add(mapToDto(event));
            }
        }

        return matches;
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentWebhookEventDto getWebhookDetail(Long eventId, UserPrincipal principal) {
        BillingWebhookEventEntity event = webhookEventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Webhook event not found: " + eventId));
        return mapToDto(event);
    }

    private PaymentWebhookEventDto mapToDto(BillingWebhookEventEntity event) {
        return PaymentWebhookEventDto.builder()
                .id(event.getId())
                .eventId(event.getEventId())
                .provider(event.getProvider() != null ? event.getProvider().name() : "RAZORPAY")
                .providerEventId(event.getProviderEventId())
                .eventType(event.getEventType())
                .status(event.getStatus() != null ? event.getStatus().name() : "ACCEPTED")
                .signatureValid(event.isSignatureValid())
                .attemptCount(event.getAttemptCount())
                .maxAttempts(event.getMaxAttempts())
                .failureCategory(event.getFailureCategory())
                .failureReason(event.getFailureReason() != null ? secretSanitizer.sanitize(event.getFailureReason()) : null)
                .providerOrderId(event.getProviderOrderId())
                .providerPaymentId(event.getProviderPaymentId())
                .createdAt(event.getCreatedAt())
                .processedAt(event.getProcessedAt())
                .build();
    }
}

