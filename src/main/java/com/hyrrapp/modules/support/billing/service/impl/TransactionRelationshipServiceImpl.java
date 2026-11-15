package com.hyrrapp.modules.support.billing.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.InvoiceRepository;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.webhook.BillingWebhookEventEntity;
import com.hyrrapp.modules.billing.webhook.BillingWebhookEventRepository;
import com.hyrrapp.modules.support.billing.dto.TransactionRelationshipsDto;
import com.hyrrapp.modules.support.billing.entity.BillingPaymentReceiptEntity;
import com.hyrrapp.modules.support.billing.entity.SupportBillingCaseEntity;
import com.hyrrapp.modules.support.billing.repository.BillingPaymentReceiptRepository;
import com.hyrrapp.modules.support.billing.repository.SupportBillingCaseRepository;
import com.hyrrapp.modules.support.billing.service.TransactionRelationshipService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class TransactionRelationshipServiceImpl implements TransactionRelationshipService {

    private final PaymentTransactionRepository paymentTransactionRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository planRepository;
    private final InvoiceRepository invoiceRepository;
    private final BillingPaymentReceiptRepository receiptRepository;
    private final SupportBillingCaseRepository billingCaseRepository;
    private final BillingWebhookEventRepository webhookEventRepository;

    @Override
    @Transactional(readOnly = true)
    public TransactionRelationshipsDto getRelationships(Long transactionId, UserPrincipal principal) {
        PaymentTransactionEntity tx = paymentTransactionRepository.findById(transactionId)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found: " + transactionId));

        List<String> discrepancies = new ArrayList<>();
        boolean missingSubscription = false;
        boolean missingInvoice = false;
        boolean missingReceipt = false;

        // 1. Subscription lookup
        SubscriptionEntity subscription = null;
        String planName = null;
        if (tx.getSubscriptionId() != null) {
            subscription = subscriptionRepository.findById(tx.getSubscriptionId()).orElse(null);
            if (subscription != null && subscription.getPlanId() != null) {
                planName = planRepository.findById(subscription.getPlanId())
                        .map(SubscriptionPlanEntity::getName).orElse(null);
            }
        } else {
            missingSubscription = true;
            discrepancies.add("Transaction does not reference a subscription.");
        }

        // 2. Invoice lookup
        InvoiceEntity invoice = invoiceRepository.findByTransactionId(tx.getId()).orElse(null);
        if (invoice == null && tx.getStatus() == TransactionStatus.SUCCEEDED) {
            missingInvoice = true;
            discrepancies.add("Transaction is SUCCEEDED but has no associated invoice record.");
        }

        // 3. Receipt lookup
        BillingPaymentReceiptEntity receipt = receiptRepository.findByTransactionId(tx.getId()).orElse(null);
        if (receipt == null && tx.getStatus() == TransactionStatus.SUCCEEDED) {
            missingReceipt = true;
            discrepancies.add("Transaction is SUCCEEDED but has no issued payment receipt.");
        }

        // 4. Linked Support Case
        SupportBillingCaseEntity billingCase = null;
        List<SupportBillingCaseEntity> cases = billingCaseRepository.findByTransactionId(tx.getId());
        if (!cases.isEmpty()) {
            billingCase = cases.get(0);
        }

        // 5. Related Webhook Events count
        int webhookCount = 0;
        if (tx.getProviderPaymentId() != null && !tx.getProviderPaymentId().isBlank()) {
            List<BillingWebhookEventEntity> allRecent = webhookEventRepository.findTop50ByOrderByCreatedAtDesc();
            webhookCount = (int) allRecent.stream()
                    .filter(e -> tx.getProviderPaymentId().equalsIgnoreCase(e.getProviderPaymentId()) ||
                            (tx.getProviderOrderId() != null && tx.getProviderOrderId().equalsIgnoreCase(e.getProviderOrderId())))
                    .count();
        }

        return TransactionRelationshipsDto.builder()
                .transactionId(tx.getId())
                .transactionNo(tx.getTransactionNo())
                .customerId(tx.getCustomerId())
                .customerName(tx.getCustomerName())
                .customerEmail(tx.getCustomerEmail())
                .companyId(invoice != null ? invoice.getCompanyId() : null)
                .subscriptionId(subscription != null ? subscription.getId() : null)
                .subscriptionStatus(subscription != null ? subscription.getStatus().name() : "NONE")
                .planName(planName)
                .invoiceId(invoice != null ? invoice.getId() : null)
                .invoiceNumber(invoice != null ? invoice.getInvoiceNumber() : null)
                .invoiceStatus(invoice != null ? invoice.getStatus().name() : null)
                .receiptId(receipt != null ? receipt.getId() : null)
                .receiptNumber(receipt != null ? receipt.getReceiptNumber() : null)
                .receiptStatus(receipt != null ? receipt.getStatus() : null)
                .caseId(billingCase != null ? billingCase.getId() : null)
                .caseReference(billingCase != null ? billingCase.getCaseReference() : null)
                .caseStatus(billingCase != null ? billingCase.getStatus() : null)
                .webhookCount(webhookCount)
                .missingSubscription(missingSubscription)
                .missingInvoice(missingInvoice)
                .missingReceipt(missingReceipt)
                .relationshipDiscrepancies(discrepancies)
                .build();
    }
}

