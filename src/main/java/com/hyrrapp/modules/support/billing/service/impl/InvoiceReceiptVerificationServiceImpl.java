package com.hyrrapp.modules.support.billing.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.InvoiceRepository;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.support.billing.dto.InvoiceVerificationDto;
import com.hyrrapp.modules.support.billing.dto.IssuePaymentReceiptRequest;
import com.hyrrapp.modules.support.billing.dto.ReceiptVerificationDto;
import com.hyrrapp.modules.support.billing.entity.BillingPaymentReceiptEntity;
import com.hyrrapp.modules.support.billing.repository.BillingPaymentReceiptRepository;
import com.hyrrapp.modules.support.billing.sanitizer.BillingSecretSanitizer;
import com.hyrrapp.modules.support.billing.service.InvoiceReceiptVerificationService;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class InvoiceReceiptVerificationServiceImpl implements InvoiceReceiptVerificationService {

    private final InvoiceRepository invoiceRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final BillingPaymentReceiptRepository receiptRepository;
    private final BillingSecretSanitizer secretSanitizer;

    @Override
    @Transactional(readOnly = true)
    public InvoiceVerificationDto verifyInvoice(Long invoiceId, UserPrincipal principal) {
        InvoiceEntity invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + invoiceId));
        return buildInvoiceVerification(invoice);
    }

    @Override
    @Transactional(readOnly = true)
    public InvoiceVerificationDto getInvoiceByTransactionId(Long transactionId, UserPrincipal principal) {
        InvoiceEntity invoice = invoiceRepository.findByTransactionId(transactionId)
                .orElseThrow(() -> new ResourceNotFoundException("No invoice associated with transaction: " + transactionId));
        return buildInvoiceVerification(invoice);
    }

    @Override
    @Transactional(readOnly = true)
    public ReceiptVerificationDto verifyReceipt(Long receiptId, UserPrincipal principal) {
        BillingPaymentReceiptEntity receipt = receiptRepository.findById(receiptId)
                .orElseThrow(() -> new ResourceNotFoundException("Receipt not found: " + receiptId));
        return buildReceiptVerification(receipt);
    }

    @Override
    @Transactional(readOnly = true)
    public ReceiptVerificationDto getReceiptByTransactionId(Long transactionId, UserPrincipal principal) {
        BillingPaymentReceiptEntity receipt = receiptRepository.findByTransactionId(transactionId)
                .orElseThrow(() -> new ResourceNotFoundException("No receipt found for transaction: " + transactionId));
        return buildReceiptVerification(receipt);
    }

    @Override
    @Transactional
    public ReceiptVerificationDto issueOrRegenerateReceipt(IssuePaymentReceiptRequest request, UserPrincipal principal) {
        checkAuditorMutation(principal);

        PaymentTransactionEntity tx = paymentTransactionRepository.findById(request.getTransactionId())
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found: " + request.getTransactionId()));

        if (tx.getStatus() != TransactionStatus.SUCCEEDED) {
            throw new BadRequestException("Receipt cannot be issued for non-succeeded transaction (current status: " + tx.getStatus() + ")");
        }

        Optional<BillingPaymentReceiptEntity> existing = receiptRepository.findByTransactionId(tx.getId());
        BillingPaymentReceiptEntity receipt;

        if (existing.isPresent()) {
            receipt = existing.get();
            receipt.setUpdatedAt(LocalDateTime.now());
            receipt.setStatus("ISSUED");
        } else {
            long count = receiptRepository.count() + 1;
            String receiptNo = String.format("RCPT-%d-%04d", Year.now().getValue(), count);
            Optional<InvoiceEntity> invOpt = invoiceRepository.findByTransactionId(tx.getId());

            receipt = BillingPaymentReceiptEntity.builder()
                    .receiptNumber(receiptNo)
                    .transactionId(tx.getId())
                    .invoiceId(invOpt.map(InvoiceEntity::getId).orElse(null))
                    .subscriptionId(tx.getSubscriptionId())
                    .customerId(tx.getCustomerId())
                    .customerType(tx.getCustomerType() != null ? tx.getCustomerType().name() : "INDIVIDUAL")
                    .customerName(tx.getCustomerName())
                    .customerEmail(tx.getCustomerEmail())
                    .amount(tx.getAmount())
                    .currency(tx.getCurrency() != null ? tx.getCurrency() : "INR")
                    .paymentMethodMasked(secretSanitizer.maskCardNumber(tx.getTransactionNo()))
                    .paymentProvider(tx.getProvider() != null ? tx.getProvider().name() : "RAZORPAY")
                    .providerPaymentId(tx.getProviderPaymentId())
                    .status("ISSUED")
                    .storageReference("receipts/" + Year.now().getValue() + "/" + receiptNo + ".pdf")
                    .issuedAt(LocalDateTime.now())
                    .createdBy(principal != null ? principal.getUsername() : "SYSTEM")
                    .build();
        }

        BillingPaymentReceiptEntity saved = receiptRepository.save(receipt);
        return buildReceiptVerification(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReceiptVerificationDto> searchReceipts(String status, String query, Pageable pageable, UserPrincipal principal) {
        String cleanStatus = (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) ? status.trim().toUpperCase() : null;
        String cleanQuery = (query != null && !query.isBlank()) ? query.trim() : null;

        Page<BillingPaymentReceiptEntity> page = receiptRepository.searchReceipts(cleanStatus, cleanQuery, pageable);
        List<ReceiptVerificationDto> dtos = page.getContent().stream()
                .map(this::buildReceiptVerification)
                .collect(Collectors.toList());

        return new PageImpl<>(dtos, pageable, page.getTotalElements());
    }

    private InvoiceVerificationDto buildInvoiceVerification(InvoiceEntity invoice) {
        List<String> discrepancies = new ArrayList<>();
        boolean subValid = false;
        boolean txValid = false;
        boolean paymentConsistent = true;

        if (invoice.getSubscriptionId() != null) {
            Optional<SubscriptionEntity> sub = subscriptionRepository.findById(invoice.getSubscriptionId());
            subValid = sub.isPresent();
            if (!subValid) {
                discrepancies.add("Invoice references invalid subscription ID: " + invoice.getSubscriptionId());
            }
        }

        if (invoice.getTransactionId() != null) {
            Optional<PaymentTransactionEntity> txOpt = paymentTransactionRepository.findById(invoice.getTransactionId());
            txValid = txOpt.isPresent();
            if (txValid) {
                PaymentTransactionEntity tx = txOpt.get();
                if ("PAID".equalsIgnoreCase(invoice.getPaymentStatus()) && tx.getStatus() != TransactionStatus.SUCCEEDED) {
                    paymentConsistent = false;
                    discrepancies.add("Invoice marked as PAID but associated transaction " + tx.getTransactionNo() + " status is " + tx.getStatus());
                }
                if (tx.getAmount().compareTo(invoice.getTotalAmount()) != 0) {
                    discrepancies.add("Invoice total amount (" + invoice.getTotalAmount() + ") does not match transaction amount (" + tx.getAmount() + ")");
                }
            } else {
                discrepancies.add("Invoice references missing transaction ID: " + invoice.getTransactionId());
            }
        } else if ("PAID".equalsIgnoreCase(invoice.getPaymentStatus())) {
            paymentConsistent = false;
            discrepancies.add("Invoice is marked as PAID but lacks an associated payment transaction reference.");
        }

        return InvoiceVerificationDto.builder()
                .invoiceId(invoice.getId())
                .invoiceNumber(invoice.getInvoiceNumber())
                .status(invoice.getStatus() != null ? invoice.getStatus().name() : "ISSUED")
                .paymentStatus(invoice.getPaymentStatus())
                .totalAmount(invoice.getTotalAmount())
                .amountPaid(invoice.getAmountPaid())
                .amountDue(invoice.getAmountDue())
                .currency(invoice.getCurrency() != null ? invoice.getCurrency() : "INR")
                .subscriptionId(invoice.getSubscriptionId())
                .transactionId(invoice.getTransactionId())
                .companyId(invoice.getCompanyId())
                .userId(invoice.getUserId())
                .customerName(invoice.getCustomerName())
                .customerEmail(invoice.getCustomerEmail())
                .invoiceDate(invoice.getInvoiceDate())
                .dueDate(invoice.getDueDate())
                .documentStatus(invoice.getDocumentStatus() != null ? invoice.getDocumentStatus().name() : "PENDING")
                .subscriptionValid(subValid)
                .transactionValid(txValid)
                .paymentStatusConsistent(paymentConsistent)
                .hasDocument(invoice.getDocumentStatus() == InvoiceDocumentStatus.GENERATED)
                .discrepancies(discrepancies)
                .build();
    }

    private ReceiptVerificationDto buildReceiptVerification(BillingPaymentReceiptEntity receipt) {
        List<String> discrepancies = new ArrayList<>();
        Optional<PaymentTransactionEntity> txOpt = paymentTransactionRepository.findById(receipt.getTransactionId());
        boolean txValid = txOpt.isPresent();
        String txStatus = "UNKNOWN";
        boolean amountConsistent = true;

        if (txValid) {
            PaymentTransactionEntity tx = txOpt.get();
            txStatus = tx.getStatus().name();
            if (tx.getStatus() != TransactionStatus.SUCCEEDED) {
                discrepancies.add("Receipt exists for non-succeeded transaction (status: " + tx.getStatus() + ")");
            }
            if (tx.getAmount().compareTo(receipt.getAmount()) != 0) {
                amountConsistent = false;
                discrepancies.add("Receipt amount (" + receipt.getAmount() + ") does not match transaction amount (" + tx.getAmount() + ")");
            }
        } else {
            discrepancies.add("Receipt references non-existent transaction ID: " + receipt.getTransactionId());
        }

        String invoiceNumber = null;
        if (receipt.getInvoiceId() != null) {
            invoiceNumber = invoiceRepository.findById(receipt.getInvoiceId())
                    .map(InvoiceEntity::getInvoiceNumber).orElse(null);
        }

        return ReceiptVerificationDto.builder()
                .receiptId(receipt.getId())
                .receiptNumber(receipt.getReceiptNumber())
                .transactionId(receipt.getTransactionId())
                .transactionNo(txOpt.map(PaymentTransactionEntity::getTransactionNo).orElse(null))
                .invoiceId(receipt.getInvoiceId())
                .invoiceNumber(invoiceNumber)
                .subscriptionId(receipt.getSubscriptionId())
                .customerId(receipt.getCustomerId())
                .customerName(receipt.getCustomerName())
                .customerEmail(receipt.getCustomerEmail())
                .amount(receipt.getAmount())
                .currency(receipt.getCurrency())
                .paymentMethodMasked(receipt.getPaymentMethodMasked())
                .status(receipt.getStatus())
                .issuedAt(receipt.getIssuedAt())
                .transactionStatus(txStatus)
                .transactionValid(txValid)
                .amountConsistent(amountConsistent)
                .hasDocument(receipt.getStorageReference() != null && !receipt.getStorageReference().isBlank())
                .discrepancies(discrepancies)
                .build();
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
                log.warn("Auditor Zero-Mutation Guard: Auditor attempted receipt mutation");
                throw new AccessDeniedException("Auditor Zero-Mutation Guard: Read-only auditor cannot issue or modify receipts");
            }
        }
    }
}

