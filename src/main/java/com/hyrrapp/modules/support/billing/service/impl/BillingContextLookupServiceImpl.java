package com.hyrrapp.modules.support.billing.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.billing.entity.InvoiceEntity;
import com.hyrrapp.modules.billing.entity.PaymentTransactionEntity;
import com.hyrrapp.modules.billing.repository.InvoiceRepository;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.support.billing.dto.InvoiceInvestigationDto;
import com.hyrrapp.modules.support.billing.dto.PaymentInvestigationDto;
import com.hyrrapp.modules.support.billing.service.BillingContextLookupService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class BillingContextLookupServiceImpl implements BillingContextLookupService {

    private final PaymentTransactionRepository paymentTransactionRepository;
    private final InvoiceRepository invoiceRepository;

    @Override
    @Transactional(readOnly = true)
    public List<PaymentInvestigationDto> getPaymentsBySubscription(Long subscriptionId) {
        List<PaymentTransactionEntity> list = paymentTransactionRepository.findBySubscriptionId(subscriptionId);
        return list.stream().map(this::mapPayment).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentInvestigationDto getPaymentByTransactionId(Long transactionId) {
        PaymentTransactionEntity entity = paymentTransactionRepository.findById(transactionId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment transaction not found with id: " + transactionId));
        return mapPayment(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentInvestigationDto getPaymentByTransactionNo(String transactionNo) {
        PaymentTransactionEntity entity = paymentTransactionRepository.findByTransactionNo(transactionNo)
                .orElseThrow(() -> new ResourceNotFoundException("Payment transaction not found with transactionNo: " + transactionNo));
        return mapPayment(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InvoiceInvestigationDto> getInvoicesBySubscription(Long subscriptionId) {
        List<InvoiceEntity> list = invoiceRepository.findBySubscriptionId(subscriptionId);
        return list.stream().map(this::mapInvoice).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public InvoiceInvestigationDto getInvoiceById(Long invoiceId) {
        InvoiceEntity entity = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found with id: " + invoiceId));
        return mapInvoice(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public InvoiceInvestigationDto getInvoiceByNumber(String invoiceNumber) {
        InvoiceEntity entity = invoiceRepository.findByInvoiceNumber(invoiceNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found with number: " + invoiceNumber));
        return mapInvoice(entity);
    }

    private PaymentInvestigationDto mapPayment(PaymentTransactionEntity entity) {
        // Derive masked card representation
        String maskedCard = "****-****-****-****";
        if (entity.getProviderPaymentId() != null && entity.getProviderPaymentId().length() >= 4) {
            String last4 = entity.getProviderPaymentId().substring(entity.getProviderPaymentId().length() - 4);
            maskedCard = "****-****-****-" + last4;
        }

        // Check duplicate risk
        boolean isDupRisk = false;
        if (entity.getSubscriptionId() != null && entity.getAmount() != null) {
            List<PaymentTransactionEntity> siblingTxs = paymentTransactionRepository.findBySubscriptionId(entity.getSubscriptionId());
            long matchCount = siblingTxs.stream()
                    .filter(t -> !Objects.equals(t.getId(), entity.getId()) &&
                            t.getAmount() != null && t.getAmount().compareTo(entity.getAmount()) == 0)
                    .count();
            if (matchCount > 0) {
                isDupRisk = true;
            }
        }

        return PaymentInvestigationDto.builder()
                .transactionId(entity.getId())
                .transactionNo(entity.getTransactionNo())
                .billingAccountId(entity.getBillingAccountId())
                .subscriptionId(entity.getSubscriptionId())
                .customerId(entity.getCustomerId())
                .customerType(entity.getCustomerType() != null ? entity.getCustomerType().name() : null)
                .customerEmail(entity.getCustomerEmail())
                .amount(entity.getAmount())
                .currency(entity.getCurrency() != null ? entity.getCurrency() : "USD")
                .status(entity.getStatus() != null ? entity.getStatus().name() : "UNKNOWN")
                .maskedCardNumber(maskedCard)
                .provider(entity.getProvider() != null ? entity.getProvider().name() : null)
                .providerOrderId(entity.getProviderOrderId())
                .providerPaymentId(entity.getProviderPaymentId())
                .failureCode(entity.getFailureCode())
                .failureReason(entity.getFailureReason())
                .createdAt(entity.getCreatedAt())
                .isDuplicateRisk(isDupRisk)
                .build();
    }

    private InvoiceInvestigationDto mapInvoice(InvoiceEntity entity) {
        return InvoiceInvestigationDto.builder()
                .invoiceId(entity.getId())
                .invoiceNumber(entity.getInvoiceNumber())
                .billingAccountId(entity.getBillingAccountId())
                .subscriptionId(entity.getSubscriptionId())
                .transactionId(entity.getTransactionId())
                .companyId(entity.getCompanyId())
                .userId(entity.getUserId())
                .subtotal(entity.getSubtotal())
                .taxAmount(entity.getTaxAmount())
                .totalAmount(entity.getTotalAmount())
                .currency(entity.getCurrency() != null ? entity.getCurrency() : "USD")
                .status(entity.getStatus() != null ? entity.getStatus().name() : "UNKNOWN")
                .paymentStatus(entity.getPaymentStatus())
                .invoiceDate(entity.getInvoiceDate())
                .dueDate(entity.getDueDate())
                .paidAt("PAID".equalsIgnoreCase(entity.getPaymentStatus()) ? entity.getUpdatedAt() : null)
                .downloadUrl("/api/v1/billing/invoices/" + entity.getId() + "/download")
                .build();
    }
}
