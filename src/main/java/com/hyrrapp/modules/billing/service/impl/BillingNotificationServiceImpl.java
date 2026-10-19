package com.hyrrapp.modules.billing.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.email.dto.EmailResponse;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailMessage;
import com.hyrrapp.modules.email.entity.EmailStatus;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.mapper.EmailMapper;
import com.hyrrapp.modules.email.repository.EmailMessageRepository;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.service.BillingNotificationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class BillingNotificationServiceImpl implements BillingNotificationService {

    private final EmailCommunicationService emailCommunicationService;
    private final EmailMessageRepository emailMessageRepository;
    private final SuperAdminAuditLogService auditLogService;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final SubscriptionPlanRepository subscriptionPlanRepository;
    private final SubscriptionRepository subscriptionRepository;

    @Override
    public void sendPaymentConfirmationNotification(PaymentTransactionEntity tx, InvoiceEntity invoice) {
        if (tx == null) return;
        try {
            String recipientEmail = tx.getCustomerEmail() != null ? tx.getCustomerEmail() : "billing@hyrrapp.com";
            String customerName = resolveCustomerName(tx.getCustomerName(), tx.getCustomerType());
            String invoiceNo = invoice != null ? invoice.getInvoiceNumber() : "INV-" + tx.getId();
            String amount = formatAmount(tx.getAmount());
            String currency = tx.getCurrency() != null ? tx.getCurrency() : "INR";
            String planName = resolvePlanName(tx.getPlanId());
            String txNo = tx.getTransactionNo() != null ? tx.getTransactionNo() : "TX-" + tx.getId();

            Map<String, Object> vars = new HashMap<>();
            vars.put("customer_name", customerName);
            vars.put("recipientName", customerName);
            vars.put("invoice_number", invoiceNo);
            vars.put("amount", amount);
            vars.put("currency", currency);
            vars.put("plan_name", planName);
            vars.put("transaction_id", txNo);
            vars.put("support_email", "billing@hyrrapp.com");

            SendEmailRequest request = SendEmailRequest.builder()
                    .recipientEmail(recipientEmail)
                    .recipientName(customerName)
                    .emailType(EmailType.PAYMENT_CONFIRMATION)
                    .subject("Payment Receipt & Confirmation — " + invoiceNo)
                    .templateVariables(vars)
                    .relatedResourceType("TRANSACTION")
                    .relatedResourceId(tx.getId())
                    .idempotencyKey("BILLING_PAY_CONFIRM_" + tx.getId() + "_" + txNo)
                    .build();

            emailCommunicationService.sendEmail(request);
            log.info("Queued payment confirmation notification for transaction ID: {} to {}", tx.getId(), recipientEmail);
        } catch (Exception e) {
            log.error("Failed to send payment confirmation notification for transaction ID {}: {}", tx.getId(), e.getMessage());
        }
    }

    @Override
    public void sendPaymentFailedNotification(PaymentTransactionEntity tx, String failureReason) {
        if (tx == null) return;
        try {
            String recipientEmail = tx.getCustomerEmail() != null ? tx.getCustomerEmail() : "billing@hyrrapp.com";
            String customerName = resolveCustomerName(tx.getCustomerName(), tx.getCustomerType());
            String amount = formatAmount(tx.getAmount());
            String currency = tx.getCurrency() != null ? tx.getCurrency() : "INR";
            String planName = resolvePlanName(tx.getPlanId());

            Map<String, Object> vars = new HashMap<>();
            vars.put("customer_name", customerName);
            vars.put("recipientName", customerName);
            vars.put("amount", amount);
            vars.put("currency", currency);
            vars.put("plan_name", planName);
            vars.put("failure_reason", failureReason != null ? failureReason : "Transaction authorization declined");
            vars.put("support_email", "billing@hyrrapp.com");

            SendEmailRequest request = SendEmailRequest.builder()
                    .recipientEmail(recipientEmail)
                    .recipientName(customerName)
                    .emailType(EmailType.PAYMENT_FAILED)
                    .subject("Action Required: Payment Attempt Failed — HirrApp")
                    .templateVariables(vars)
                    .relatedResourceType("TRANSACTION")
                    .relatedResourceId(tx.getId())
                    .idempotencyKey("BILLING_PAY_FAIL_" + tx.getId() + "_" + System.currentTimeMillis() / 60000)
                    .build();

            emailCommunicationService.sendEmail(request);
            log.info("Queued payment failure notification for transaction ID: {} to {}", tx.getId(), recipientEmail);
        } catch (Exception e) {
            log.error("Failed to send payment failure notification for transaction ID {}: {}", tx.getId(), e.getMessage());
        }
    }

    @Override
    public void sendInvoiceIssuedNotification(InvoiceEntity invoice) {
        if (invoice == null) return;
        try {
            String recipientEmail = invoice.getCustomerEmail() != null ? invoice.getCustomerEmail() : "billing@hyrrapp.com";
            String customerName = invoice.getCustomerName() != null ? invoice.getCustomerName() : "Customer";
            String amount = formatAmount(invoice.getTotalAmount());
            String currency = invoice.getCurrency() != null ? invoice.getCurrency() : "INR";

            Map<String, Object> vars = new HashMap<>();
            vars.put("customer_name", customerName);
            vars.put("recipientName", customerName);
            vars.put("invoice_number", invoice.getInvoiceNumber());
            vars.put("amount", amount);
            vars.put("currency", currency);
            vars.put("plan_name", "HirrApp Subscription Services");

            SendEmailRequest request = SendEmailRequest.builder()
                    .recipientEmail(recipientEmail)
                    .recipientName(customerName)
                    .emailType(EmailType.INVOICE_ISSUED)
                    .subject("New Invoice Issued: " + invoice.getInvoiceNumber() + " — HirrApp")
                    .templateVariables(vars)
                    .relatedResourceType("INVOICE")
                    .relatedResourceId(invoice.getId())
                    .idempotencyKey("BILLING_INV_ISSUED_" + invoice.getId() + "_" + invoice.getInvoiceNumber())
                    .build();

            emailCommunicationService.sendEmail(request);
            log.info("Queued invoice notification for invoice {}: {}", invoice.getInvoiceNumber(), recipientEmail);
        } catch (Exception e) {
            log.error("Failed to send invoice notification for invoice {}: {}", invoice.getInvoiceNumber(), e.getMessage());
        }
    }

    @Override
    public void sendRenewalReminderNotification(SubscriptionEntity sub) {
        if (sub == null) return;
        try {
            String recipientEmail = resolveSubscriptionEmail(sub);
            String customerName = resolveSubscriptionName(sub);
            String planName = resolvePlanName(sub.getPlanId());
            String renewalDate = sub.getNextBillingDate() != null ? sub.getNextBillingDate().toString() : "Upcoming";
            String amount = formatAmount(sub.getCurrentPrice());

            Map<String, Object> vars = new HashMap<>();
            vars.put("customer_name", customerName);
            vars.put("recipientName", customerName);
            vars.put("plan_name", planName);
            vars.put("renewal_date", renewalDate);
            vars.put("amount", amount);
            vars.put("currency", sub.getCurrency() != null ? sub.getCurrency() : "INR");

            SendEmailRequest request = SendEmailRequest.builder()
                    .recipientEmail(recipientEmail)
                    .recipientName(customerName)
                    .emailType(EmailType.RENEWAL_REMINDER)
                    .subject("Upcoming Subscription Renewal Reminder — HirrApp")
                    .templateVariables(vars)
                    .relatedResourceType("SUBSCRIPTION")
                    .relatedResourceId(sub.getId())
                    .idempotencyKey("BILLING_RN_REM_" + sub.getId() + "_" + renewalDate)
                    .build();

            emailCommunicationService.sendEmail(request);
            log.info("Queued renewal reminder for sub ID {}: {}", sub.getId(), recipientEmail);
        } catch (Exception e) {
            log.error("Failed to send renewal reminder for sub ID {}: {}", sub.getId(), e.getMessage());
        }
    }

    @Override
    public void sendRenewalConfirmationNotification(SubscriptionEntity sub, PaymentTransactionEntity tx) {
        if (sub == null) return;
        try {
            String recipientEmail = resolveSubscriptionEmail(sub);
            String customerName = resolveSubscriptionName(sub);
            String planName = resolvePlanName(sub.getPlanId());
            String amount = tx != null ? formatAmount(tx.getAmount()) : formatAmount(sub.getCurrentPrice());

            Map<String, Object> vars = new HashMap<>();
            vars.put("customer_name", customerName);
            vars.put("recipientName", customerName);
            vars.put("plan_name", planName);
            vars.put("amount", amount);
            vars.put("currency", sub.getCurrency() != null ? sub.getCurrency() : "INR");

            SendEmailRequest request = SendEmailRequest.builder()
                    .recipientEmail(recipientEmail)
                    .recipientName(customerName)
                    .emailType(EmailType.RENEWAL_CONFIRMATION)
                    .subject("Subscription Renewed Successfully — HirrApp")
                    .templateVariables(vars)
                    .relatedResourceType("SUBSCRIPTION")
                    .relatedResourceId(sub.getId())
                    .idempotencyKey("BILLING_RN_CONF_" + sub.getId() + "_" + (tx != null ? tx.getId() : System.currentTimeMillis()))
                    .build();

            emailCommunicationService.sendEmail(request);
            log.info("Queued renewal confirmation for sub ID {}: {}", sub.getId(), recipientEmail);
        } catch (Exception e) {
            log.error("Failed to send renewal confirmation for sub ID {}: {}", sub.getId(), e.getMessage());
        }
    }

    @Override
    public void sendRenewalFailedNotification(SubscriptionEntity sub, String failureReason) {
        if (sub == null) return;
        try {
            String recipientEmail = resolveSubscriptionEmail(sub);
            String customerName = resolveSubscriptionName(sub);
            String planName = resolvePlanName(sub.getPlanId());

            Map<String, Object> vars = new HashMap<>();
            vars.put("customer_name", customerName);
            vars.put("recipientName", customerName);
            vars.put("plan_name", planName);
            vars.put("failure_reason", failureReason != null ? failureReason : "Payment decline during automatic renewal");
            vars.put("support_email", "billing@hyrrapp.com");

            SendEmailRequest request = SendEmailRequest.builder()
                    .recipientEmail(recipientEmail)
                    .recipientName(customerName)
                    .emailType(EmailType.RENEWAL_FAILED)
                    .subject("Subscription Renewal Failed — HirrApp")
                    .templateVariables(vars)
                    .relatedResourceType("SUBSCRIPTION")
                    .relatedResourceId(sub.getId())
                    .idempotencyKey("BILLING_RN_FAIL_" + sub.getId() + "_" + System.currentTimeMillis() / 60000)
                    .build();

            emailCommunicationService.sendEmail(request);
            log.info("Queued renewal failure notification for sub ID {}: {}", sub.getId(), recipientEmail);
        } catch (Exception e) {
            log.error("Failed to send renewal failure notification for sub ID {}: {}", sub.getId(), e.getMessage());
        }
    }

    @Override
    public void sendSubscriptionActivatedNotification(SubscriptionEntity sub) {
        if (sub == null) return;
        try {
            String recipientEmail = resolveSubscriptionEmail(sub);
            String customerName = resolveSubscriptionName(sub);
            String planName = resolvePlanName(sub.getPlanId());

            Map<String, Object> vars = new HashMap<>();
            vars.put("customer_name", customerName);
            vars.put("recipientName", customerName);
            vars.put("plan_name", planName);

            SendEmailRequest request = SendEmailRequest.builder()
                    .recipientEmail(recipientEmail)
                    .recipientName(customerName)
                    .emailType(EmailType.SUBSCRIPTION_ACTIVATED)
                    .subject("Subscription Activated — HirrApp")
                    .templateVariables(vars)
                    .relatedResourceType("SUBSCRIPTION")
                    .relatedResourceId(sub.getId())
                    .idempotencyKey("BILLING_SUB_ACT_" + sub.getId() + "_" + sub.getStatus())
                    .build();

            emailCommunicationService.sendEmail(request);
            log.info("Queued subscription activation notice for sub ID {}: {}", sub.getId(), recipientEmail);
        } catch (Exception e) {
            log.error("Failed to send subscription activation notice for sub ID {}: {}", sub.getId(), e.getMessage());
        }
    }

    @Override
    public void sendSubscriptionUpdatedNotification(SubscriptionEntity sub, String oldPlanName, String newPlanName) {
        if (sub == null) return;
        try {
            String recipientEmail = resolveSubscriptionEmail(sub);
            String customerName = resolveSubscriptionName(sub);

            Map<String, Object> vars = new HashMap<>();
            vars.put("customer_name", customerName);
            vars.put("recipientName", customerName);
            vars.put("plan_name", newPlanName != null ? newPlanName : "Updated Plan");
            vars.put("old_plan_name", oldPlanName != null ? oldPlanName : "Previous Plan");

            SendEmailRequest request = SendEmailRequest.builder()
                    .recipientEmail(recipientEmail)
                    .recipientName(customerName)
                    .emailType(EmailType.SUBSCRIPTION_UPDATED)
                    .subject("Subscription Updated — HirrApp")
                    .templateVariables(vars)
                    .relatedResourceType("SUBSCRIPTION")
                    .relatedResourceId(sub.getId())
                    .idempotencyKey("BILLING_SUB_UPD_" + sub.getId() + "_" + System.currentTimeMillis())
                    .build();

            emailCommunicationService.sendEmail(request);
            log.info("Queued subscription updated notice for sub ID {}: {}", sub.getId(), recipientEmail);
        } catch (Exception e) {
            log.error("Failed to send subscription updated notice for sub ID {}: {}", sub.getId(), e.getMessage());
        }
    }

    @Override
    public void sendCancellationScheduledNotification(SubscriptionEntity sub, String reason) {
        if (sub == null) return;
        try {
            String recipientEmail = resolveSubscriptionEmail(sub);
            String customerName = resolveSubscriptionName(sub);

            Map<String, Object> vars = new HashMap<>();
            vars.put("customer_name", customerName);
            vars.put("recipientName", customerName);
            vars.put("plan_name", resolvePlanName(sub.getPlanId()));
            vars.put("cancellation_reason", reason != null ? reason : "User request");

            SendEmailRequest request = SendEmailRequest.builder()
                    .recipientEmail(recipientEmail)
                    .recipientName(customerName)
                    .emailType(EmailType.CANCELLATION_SCHEDULED)
                    .subject("Subscription Cancellation Scheduled — HirrApp")
                    .templateVariables(vars)
                    .relatedResourceType("SUBSCRIPTION")
                    .relatedResourceId(sub.getId())
                    .idempotencyKey("BILLING_CANCEL_SCH_" + sub.getId())
                    .build();

            emailCommunicationService.sendEmail(request);
            log.info("Queued cancellation scheduled notice for sub ID {}: {}", sub.getId(), recipientEmail);
        } catch (Exception e) {
            log.error("Failed to send cancellation scheduled notice for sub ID {}: {}", sub.getId(), e.getMessage());
        }
    }

    @Override
    public void sendCancellationCompletedNotification(SubscriptionEntity sub, String reason) {
        if (sub == null) return;
        try {
            String recipientEmail = resolveSubscriptionEmail(sub);
            String customerName = resolveSubscriptionName(sub);

            Map<String, Object> vars = new HashMap<>();
            vars.put("customer_name", customerName);
            vars.put("recipientName", customerName);
            vars.put("plan_name", resolvePlanName(sub.getPlanId()));
            vars.put("cancellation_reason", reason != null ? reason : "Administrative action");

            SendEmailRequest request = SendEmailRequest.builder()
                    .recipientEmail(recipientEmail)
                    .recipientName(customerName)
                    .emailType(EmailType.CANCELLATION_COMPLETED)
                    .subject("Subscription Cancellation Completed — HirrApp")
                    .templateVariables(vars)
                    .relatedResourceType("SUBSCRIPTION")
                    .relatedResourceId(sub.getId())
                    .idempotencyKey("BILLING_CANCEL_DONE_" + sub.getId())
                    .build();

            emailCommunicationService.sendEmail(request);
            log.info("Queued cancellation completed notice for sub ID {}: {}", sub.getId(), recipientEmail);
        } catch (Exception e) {
            log.error("Failed to send cancellation completed notice for sub ID {}: {}", sub.getId(), e.getMessage());
        }
    }

    @Override
    public void sendSubscriptionExpiredNotification(SubscriptionEntity sub) {
        if (sub == null) return;
        try {
            String recipientEmail = resolveSubscriptionEmail(sub);
            String customerName = resolveSubscriptionName(sub);

            Map<String, Object> vars = new HashMap<>();
            vars.put("customer_name", customerName);
            vars.put("recipientName", customerName);
            vars.put("plan_name", resolvePlanName(sub.getPlanId()));

            SendEmailRequest request = SendEmailRequest.builder()
                    .recipientEmail(recipientEmail)
                    .recipientName(customerName)
                    .emailType(EmailType.SUBSCRIPTION_EXPIRED)
                    .subject("Subscription Expired — HirrApp")
                    .templateVariables(vars)
                    .relatedResourceType("SUBSCRIPTION")
                    .relatedResourceId(sub.getId())
                    .idempotencyKey("BILLING_SUB_EXP_" + sub.getId())
                    .build();

            emailCommunicationService.sendEmail(request);
            log.info("Queued subscription expired notice for sub ID {}: {}", sub.getId(), recipientEmail);
        } catch (Exception e) {
            log.error("Failed to send subscription expired notice for sub ID {}: {}", sub.getId(), e.getMessage());
        }
    }

    @Override
    public void sendGracePeriodStartedNotification(SubscriptionEntity sub, String gracePeriodEndDate) {
        if (sub == null) return;
        try {
            String recipientEmail = resolveSubscriptionEmail(sub);
            String customerName = resolveSubscriptionName(sub);

            Map<String, Object> vars = new HashMap<>();
            vars.put("customer_name", customerName);
            vars.put("recipientName", customerName);
            vars.put("plan_name", resolvePlanName(sub.getPlanId()));
            vars.put("grace_period_end", gracePeriodEndDate != null ? gracePeriodEndDate : "7 Days");

            SendEmailRequest request = SendEmailRequest.builder()
                    .recipientEmail(recipientEmail)
                    .recipientName(customerName)
                    .emailType(EmailType.GRACE_PERIOD_STARTED)
                    .subject("Grace Period Started: Payment Update Needed — HirrApp")
                    .templateVariables(vars)
                    .relatedResourceType("SUBSCRIPTION")
                    .relatedResourceId(sub.getId())
                    .idempotencyKey("BILLING_GRACE_START_" + sub.getId() + "_" + (sub.getGracePeriodEndDate() != null ? sub.getGracePeriodEndDate() : "START"))
                    .build();

            emailCommunicationService.sendEmail(request);
            log.info("Queued grace period notice for sub ID {}: {}", sub.getId(), recipientEmail);
        } catch (Exception e) {
            log.error("Failed to send grace period notice for sub ID {}: {}", sub.getId(), e.getMessage());
        }
    }

    @Override
    public void sendRefundRequestedNotification(RefundEntity refund) {
        if (refund == null) return;
        try {
            String recipientEmail = refund.getCustomerEmail() != null ? refund.getCustomerEmail() : "billing@hyrrapp.com";
            String customerName = refund.getCustomerName() != null ? refund.getCustomerName() : "Customer";

            Map<String, Object> vars = new HashMap<>();
            vars.put("customer_name", customerName);
            vars.put("recipientName", customerName);
            vars.put("refund_number", refund.getRefundNo());
            vars.put("refund_amount", formatAmount(refund.getAmount()));
            vars.put("currency", refund.getCurrency() != null ? refund.getCurrency() : "INR");

            SendEmailRequest request = SendEmailRequest.builder()
                    .recipientEmail(recipientEmail)
                    .recipientName(customerName)
                    .emailType(EmailType.REFUND_REQUESTED)
                    .subject("Refund Request Received — HirrApp")
                    .templateVariables(vars)
                    .relatedResourceType("REFUND")
                    .relatedResourceId(refund.getId())
                    .idempotencyKey("BILLING_REF_REQ_" + refund.getId() + "_" + refund.getRefundNo())
                    .build();

            emailCommunicationService.sendEmail(request);
            log.info("Queued refund request notice for refund {}: {}", refund.getRefundNo(), recipientEmail);
        } catch (Exception e) {
            log.error("Failed to send refund request notice for refund {}: {}", refund.getRefundNo(), e.getMessage());
        }
    }

    @Override
    public void sendRefundProcessedNotification(RefundEntity refund) {
        if (refund == null) return;
        try {
            String recipientEmail = refund.getCustomerEmail() != null ? refund.getCustomerEmail() : "billing@hyrrapp.com";
            String customerName = refund.getCustomerName() != null ? refund.getCustomerName() : "Customer";

            Map<String, Object> vars = new HashMap<>();
            vars.put("customer_name", customerName);
            vars.put("recipientName", customerName);
            vars.put("refund_number", refund.getRefundNo());
            vars.put("refund_amount", formatAmount(refund.getAmount()));
            vars.put("currency", refund.getCurrency() != null ? refund.getCurrency() : "INR");
            vars.put("support_email", "billing@hyrrapp.com");

            SendEmailRequest request = SendEmailRequest.builder()
                    .recipientEmail(recipientEmail)
                    .recipientName(customerName)
                    .emailType(EmailType.REFUND_PROCESSED)
                    .subject("Refund Processed: " + refund.getRefundNo() + " — HirrApp")
                    .templateVariables(vars)
                    .relatedResourceType("REFUND")
                    .relatedResourceId(refund.getId())
                    .idempotencyKey("BILLING_REF_DONE_" + refund.getId() + "_" + refund.getRefundNo())
                    .build();

            emailCommunicationService.sendEmail(request);
            log.info("Queued refund processed notice for refund {}: {}", refund.getRefundNo(), recipientEmail);
        } catch (Exception e) {
            log.error("Failed to send refund processed notice for refund {}: {}", refund.getRefundNo(), e.getMessage());
        }
    }

    @Override
    public void sendRefundFailedNotification(RefundEntity refund, String failureReason) {
        if (refund == null) return;
        try {
            String recipientEmail = refund.getCustomerEmail() != null ? refund.getCustomerEmail() : "billing@hyrrapp.com";
            String customerName = refund.getCustomerName() != null ? refund.getCustomerName() : "Customer";

            Map<String, Object> vars = new HashMap<>();
            vars.put("customer_name", customerName);
            vars.put("recipientName", customerName);
            vars.put("refund_number", refund.getRefundNo());
            vars.put("failure_reason", failureReason != null ? failureReason : "Gateway decline during refund processing");

            SendEmailRequest request = SendEmailRequest.builder()
                    .recipientEmail(recipientEmail)
                    .recipientName(customerName)
                    .emailType(EmailType.REFUND_FAILED)
                    .subject("Refund Processing Failed — HirrApp")
                    .templateVariables(vars)
                    .relatedResourceType("REFUND")
                    .relatedResourceId(refund.getId())
                    .idempotencyKey("BILLING_REF_FAIL_" + refund.getId() + "_" + System.currentTimeMillis() / 60000)
                    .build();

            emailCommunicationService.sendEmail(request);
            log.info("Queued refund failure notice for refund {}: {}", refund.getRefundNo(), recipientEmail);
        } catch (Exception e) {
            log.error("Failed to send refund failure notice for refund {}: {}", refund.getRefundNo(), e.getMessage());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getBillingNotificationStats() {
        Map<String, Object> stats = new LinkedHashMap<>();

        long total = emailMessageRepository.count();
        long acceptedDelivered = emailMessageRepository.countByStatusIn(List.of(EmailStatus.SENT, EmailStatus.ACCEPTED, EmailStatus.DELIVERED));
        long pendingProcessing = emailMessageRepository.countByStatusIn(List.of(EmailStatus.QUEUED, EmailStatus.SENDING, EmailStatus.PROCESSING));
        long failed = emailMessageRepository.countByStatus(EmailStatus.FAILED);
        long retrying = emailMessageRepository.countByStatus(EmailStatus.RETRY_SCHEDULED);

        stats.put("totalNotifications", total);
        stats.put("acceptedDelivered", acceptedDelivered);
        stats.put("pendingProcessing", pendingProcessing);
        stats.put("failed", failed);
        stats.put("awaitingRetry", retrying);

        // Recent 5 activity logs
        Pageable top5 = PageRequest.of(0, 5, Sort.by(Sort.Direction.DESC, "createdAt"));
        List<EmailResponse> recent = emailMessageRepository.findAll(top5).stream()
                .map(EmailMapper::toResponse)
                .toList();
        stats.put("recentActivity", recent);

        return stats;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<EmailResponse> getFilteredBillingNotifications(String search, String typeStr, String statusStr, String resourceType, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));

        EmailType type = null;
        if (typeStr != null && !typeStr.isBlank()) {
            try {
                type = EmailType.valueOf(typeStr.trim().toUpperCase());
            } catch (Exception ignored) {}
        }

        EmailStatus status = null;
        if (statusStr != null && !statusStr.isBlank()) {
            try {
                status = EmailStatus.valueOf(statusStr.trim().toUpperCase());
            } catch (Exception ignored) {}
        }

        Page<EmailMessage> resultPage = emailMessageRepository.filterNotifications(search, type, status, resourceType, pageable);
        return EmailMapper.toPageResponse(resultPage);
    }

    @Override
    @Transactional(readOnly = true)
    public EmailResponse getBillingNotificationById(Long id) {
        EmailMessage message = emailMessageRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("EmailMessage", "id", id));
        return EmailMapper.toResponse(message);
    }

    @Override
    @Transactional
    public EmailResponse retryBillingNotification(Long id, String actorEmail) {
        EmailMessage message = emailMessageRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("EmailMessage", "id", id));

        String userEmail = message.getUser() != null ? message.getUser().getEmail() : message.getRecipientEmail();
        EmailResponse response = emailCommunicationService.retryFailedEmail(id, userEmail);

        try {
            auditLogService.logAction(1L, actorEmail != null ? actorEmail : "superadmin@hyrrapp.com",
                    id, message.getRecipientEmail(), "RETRY_BILLING_NOTIFICATION",
                    "Administrative retry for billing notification ID " + id + " (Status: " + response.getStatus() + ")");
        } catch (Exception e) {
            log.warn("Failed to log audit action for billing notification retry: {}", e.getMessage());
        }

        return response;
    }

    @Override
    @Transactional
    public Map<String, Object> processScheduledRetries() {
        List<EmailStatus> retryableStatuses = List.of(EmailStatus.FAILED, EmailStatus.RETRY_SCHEDULED);
        Pageable limit = PageRequest.of(0, 50, Sort.by(Sort.Direction.ASC, "createdAt"));
        List<EmailMessage> failedMessages = emailMessageRepository.findByStatusInAndAttemptCountLessThan(retryableStatuses, 3, limit);

        int attempted = 0;
        int succeeded = 0;

        for (EmailMessage msg : failedMessages) {
            attempted++;
            try {
                String userEmail = msg.getUser() != null ? msg.getUser().getEmail() : msg.getRecipientEmail();
                EmailResponse res = emailCommunicationService.retryFailedEmail(msg.getId(), userEmail);
                if (res != null && (res.getStatus() == EmailStatus.SENT || res.getStatus() == EmailStatus.DELIVERED)) {
                    succeeded++;
                }
            } catch (Exception e) {
                log.warn("Scheduled billing notification retry failed for email ID {}: {}", msg.getId(), e.getMessage());
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("attempted", attempted);
        result.put("succeeded", succeeded);
        result.put("failed", attempted - succeeded);
        return result;
    }

    private String resolveRecipientEmail(String userEmail, String billingEmail) {
        if (userEmail != null && !userEmail.isBlank()) return userEmail.trim();
        if (billingEmail != null && !billingEmail.isBlank()) return billingEmail.trim();
        return "billing@hyrrapp.com";
    }

    private String resolveCustomerName(String name, PlanAudience type) {
        if (name != null && !name.isBlank()) return name.trim();
        return type != null ? type.name() + " Account" : "Valued Customer";
    }

    private String resolveCustomerName(String name, String type) {
        if (name != null && !name.isBlank()) return name.trim();
        return type != null ? type + " Account" : "Valued Customer";
    }

    private String resolvePlanName(Long planId) {
        if (planId != null) {
            Optional<SubscriptionPlanEntity> planOpt = subscriptionPlanRepository.findById(planId);
            if (planOpt.isPresent() && planOpt.get().getName() != null) {
                return planOpt.get().getName();
            }
        }
        return "Subscription Plan";
    }

    private String resolveSubscriptionEmail(SubscriptionEntity sub) {
        if (sub.getCompanyId() != null) {
            Optional<Company> compOpt = companyRepository.findById(sub.getCompanyId());
            if (compOpt.isPresent() && compOpt.get().getEmail() != null) {
                return compOpt.get().getEmail();
            }
        }
        if (sub.getUserId() != null) {
            Optional<User> userOpt = userRepository.findById(sub.getUserId());
            if (userOpt.isPresent() && userOpt.get().getEmail() != null) {
                return userOpt.get().getEmail();
            }
        }
        return "billing@hyrrapp.com";
    }

    private String resolveSubscriptionName(SubscriptionEntity sub) {
        if (sub.getCompanyId() != null) {
            Optional<Company> compOpt = companyRepository.findById(sub.getCompanyId());
            if (compOpt.isPresent() && compOpt.get().getName() != null) {
                return compOpt.get().getName();
            }
        }
        if (sub.getUserId() != null) {
            Optional<User> userOpt = userRepository.findById(sub.getUserId());
            if (userOpt.isPresent()) {
                User u = userOpt.get();
                return (u.getFirstName() != null ? u.getFirstName() : "") + " " + (u.getLastName() != null ? u.getLastName() : "");
            }
        }
        return "Valued Subscriber";
    }

    private String formatAmount(BigDecimal amount) {
        if (amount == null) return "0.00";
        return amount.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
    }

    @Override
    public void sendDunningPaymentFailedNotification(com.hyrrapp.modules.billing.dunning.PaymentRecoveryCaseEntity recoveryCase) {
        if (recoveryCase == null) return;
        try {
            Optional<SubscriptionEntity> subOpt = subscriptionRepository.findById(recoveryCase.getSubscriptionId());
            if (subOpt.isEmpty()) return;
            SubscriptionEntity sub = subOpt.get();

            String recipientEmail = resolveSubscriptionEmail(sub);
            String customerName = resolveSubscriptionName(sub);
            String planName = resolvePlanName(sub.getPlanId());

            Map<String, Object> vars = new HashMap<>();
            vars.put("customer_name", customerName);
            vars.put("recipientName", customerName);
            vars.put("plan_name", planName);
            vars.put("amount", formatAmount(recoveryCase.getAmount()));
            vars.put("currency", recoveryCase.getCurrency());
            vars.put("failure_reason", recoveryCase.getCustomerSafeMessage() != null ? recoveryCase.getCustomerSafeMessage() : "Payment decline");
            vars.put("next_retry_date", recoveryCase.getNextRetryAt() != null ? recoveryCase.getNextRetryAt().toString() : "Shortly");
            vars.put("attempts_remaining", Math.max(0, recoveryCase.getMaxAttempts() - recoveryCase.getAttemptCount()));
            vars.put("recovery_link", "/app/user/upgrade");

            SendEmailRequest request = SendEmailRequest.builder()
                    .recipientEmail(recipientEmail)
                    .recipientName(customerName)
                    .emailType(EmailType.PAYMENT_FAILED)
                    .subject("Payment Unsuccessful — Retry Scheduled — HirrApp")
                    .templateVariables(vars)
                    .relatedResourceType("SUBSCRIPTION")
                    .relatedResourceId(sub.getId())
                    .build();

            emailCommunicationService.sendEmail(request);
            log.info("Queued dunning payment failed notification for recoveryCase: {}", recoveryCase.getRecoveryCaseRef());
        } catch (Exception e) {
            log.warn("Failed to send dunning payment failed notification for recoveryCase: {}", recoveryCase.getRecoveryCaseRef(), e);
        }
    }

    @Override
    public void sendDunningActionRequiredNotification(com.hyrrapp.modules.billing.dunning.PaymentRecoveryCaseEntity recoveryCase) {
        if (recoveryCase == null) return;
        try {
            Optional<SubscriptionEntity> subOpt = subscriptionRepository.findById(recoveryCase.getSubscriptionId());
            if (subOpt.isEmpty()) return;
            SubscriptionEntity sub = subOpt.get();

            String recipientEmail = resolveSubscriptionEmail(sub);
            String customerName = resolveSubscriptionName(sub);
            String planName = resolvePlanName(sub.getPlanId());

            Map<String, Object> vars = new HashMap<>();
            vars.put("customer_name", customerName);
            vars.put("recipientName", customerName);
            vars.put("plan_name", planName);
            vars.put("amount", formatAmount(recoveryCase.getAmount()));
            vars.put("currency", recoveryCase.getCurrency());
            vars.put("action_message", recoveryCase.getCustomerSafeMessage() != null ? recoveryCase.getCustomerSafeMessage() : "Action required to complete subscription renewal");
            vars.put("recovery_link", "/app/user/upgrade");

            SendEmailRequest request = SendEmailRequest.builder()
                    .recipientEmail(recipientEmail)
                    .recipientName(customerName)
                    .emailType(EmailType.PAYMENT_ACTION_REQUIRED)
                    .subject("Action Required: Complete Your Subscription Renewal — HirrApp")
                    .templateVariables(vars)
                    .relatedResourceType("SUBSCRIPTION")
                    .relatedResourceId(sub.getId())
                    .build();

            emailCommunicationService.sendEmail(request);
            log.info("Queued dunning action required notification for recoveryCase: {}", recoveryCase.getRecoveryCaseRef());
        } catch (Exception e) {
            log.warn("Failed to send dunning action required notification for recoveryCase: {}", recoveryCase.getRecoveryCaseRef(), e);
        }
    }

    @Override
    public void sendDunningPaymentRecoveredNotification(com.hyrrapp.modules.billing.dunning.PaymentRecoveryCaseEntity recoveryCase) {
        if (recoveryCase == null) return;
        try {
            Optional<SubscriptionEntity> subOpt = subscriptionRepository.findById(recoveryCase.getSubscriptionId());
            if (subOpt.isEmpty()) return;
            SubscriptionEntity sub = subOpt.get();

            String recipientEmail = resolveSubscriptionEmail(sub);
            String customerName = resolveSubscriptionName(sub);
            String planName = resolvePlanName(sub.getPlanId());

            Map<String, Object> vars = new HashMap<>();
            vars.put("customer_name", customerName);
            vars.put("recipientName", customerName);
            vars.put("plan_name", planName);
            vars.put("amount", formatAmount(recoveryCase.getAmount()));
            vars.put("currency", recoveryCase.getCurrency());
            vars.put("billing_cycle", sub.getCurrentPeriodEnd() != null ? sub.getCurrentPeriodEnd().toLocalDate().toString() : "Current");

            SendEmailRequest request = SendEmailRequest.builder()
                    .recipientEmail(recipientEmail)
                    .recipientName(customerName)
                    .emailType(EmailType.RENEWAL_CONFIRMATION)
                    .subject("Payment Recovered — Subscription Active — HirrApp")
                    .templateVariables(vars)
                    .relatedResourceType("SUBSCRIPTION")
                    .relatedResourceId(sub.getId())
                    .build();

            emailCommunicationService.sendEmail(request);
            log.info("Queued dunning payment recovered notification for recoveryCase: {}", recoveryCase.getRecoveryCaseRef());
        } catch (Exception e) {
            log.warn("Failed to send dunning payment recovered notification for recoveryCase: {}", recoveryCase.getRecoveryCaseRef(), e);
        }
    }

    @Override
    public void sendDunningFinalFailureNotification(com.hyrrapp.modules.billing.dunning.PaymentRecoveryCaseEntity recoveryCase) {
        if (recoveryCase == null) return;
        try {
            Optional<SubscriptionEntity> subOpt = subscriptionRepository.findById(recoveryCase.getSubscriptionId());
            if (subOpt.isEmpty()) return;
            SubscriptionEntity sub = subOpt.get();

            String recipientEmail = resolveSubscriptionEmail(sub);
            String customerName = resolveSubscriptionName(sub);
            String planName = resolvePlanName(sub.getPlanId());

            Map<String, Object> vars = new HashMap<>();
            vars.put("customer_name", customerName);
            vars.put("recipientName", customerName);
            vars.put("plan_name", planName);
            vars.put("failure_reason", "Maximum automated payment retry attempts reached without successful payment");
            vars.put("grace_period_end", recoveryCase.getGracePeriodEndDate() != null ? recoveryCase.getGracePeriodEndDate().toLocalDate().toString() : "Ended");
            vars.put("reactivation_link", "/app/user/upgrade");

            SendEmailRequest request = SendEmailRequest.builder()
                    .recipientEmail(recipientEmail)
                    .recipientName(customerName)
                    .emailType(EmailType.SUBSCRIPTION_EXPIRED)
                    .subject("Subscription Past Due — Payment Unrecovered — HirrApp")
                    .templateVariables(vars)
                    .relatedResourceType("SUBSCRIPTION")
                    .relatedResourceId(sub.getId())
                    .build();

            emailCommunicationService.sendEmail(request);
            log.info("Queued dunning final failure notification for recoveryCase: {}", recoveryCase.getRecoveryCaseRef());
        } catch (Exception e) {
            log.warn("Failed to send dunning final failure notification for recoveryCase: {}", recoveryCase.getRecoveryCaseRef(), e);
        }
    }
}
