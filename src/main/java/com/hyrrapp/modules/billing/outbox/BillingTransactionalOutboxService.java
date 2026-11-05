package com.hyrrapp.modules.billing.outbox;

import com.hyrrapp.config.CorrelationContext;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.billing.entity.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Canonical Billing Transactional Outbox Service guaranteeing atomic persistence
 * of billing domain events within the active business database transaction.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class BillingTransactionalOutboxService {

    private final TransactionalOutboxService transactionalOutboxService;

    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent publishSubscriptionActivated(SubscriptionEntity sub, String actor) {
        if (sub == null) return null;

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("subscriptionId", sub.getId());
        payload.put("billingAccountId", sub.getBillingAccountId());
        payload.put("userId", sub.getUserId());
        payload.put("companyId", sub.getCompanyId());
        payload.put("planId", sub.getPlanId());
        payload.put("status", sub.getStatus() != null ? sub.getStatus().name() : "ACTIVE");
        payload.put("currentPeriodStart", sub.getCurrentPeriodStart() != null ? sub.getCurrentPeriodStart().toString() : null);
        payload.put("currentPeriodEnd", sub.getCurrentPeriodEnd() != null ? sub.getCurrentPeriodEnd().toString() : null);
        payload.put("currency", "INR");
        payload.put("actor", actor != null ? actor : "SYSTEM");

        return recordBillingEvent(
                EventType.SUBSCRIPTION_ACTIVATED,
                "Subscription",
                sub.getId(),
                sub.getUserId(),
                resolveTenantId(sub.getCompanyId(), sub.getUserId()),
                payload
        );
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent publishSubscriptionRenewed(SubscriptionEntity sub, PaymentTransactionEntity tx, String actor) {
        if (sub == null) return null;

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("subscriptionId", sub.getId());
        payload.put("billingAccountId", sub.getBillingAccountId());
        payload.put("userId", sub.getUserId());
        payload.put("companyId", sub.getCompanyId());
        payload.put("planId", sub.getPlanId());
        payload.put("status", sub.getStatus() != null ? sub.getStatus().name() : "ACTIVE");
        payload.put("currentPeriodEnd", sub.getCurrentPeriodEnd() != null ? sub.getCurrentPeriodEnd().toString() : null);
        payload.put("transactionId", tx != null ? tx.getId() : null);
        payload.put("transactionNo", tx != null ? tx.getTransactionNo() : null);
        payload.put("amount", tx != null ? tx.getAmount() : null);
        payload.put("currency", tx != null && tx.getCurrency() != null ? tx.getCurrency() : "INR");
        payload.put("actor", actor != null ? actor : "SYSTEM");

        return recordBillingEvent(
                EventType.SUBSCRIPTION_RENEWED,
                "Subscription",
                sub.getId(),
                sub.getUserId(),
                resolveTenantId(sub.getCompanyId(), sub.getUserId()),
                payload
        );
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent publishSubscriptionCancelled(SubscriptionEntity sub, String reason, String actor) {
        if (sub == null) return null;

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("subscriptionId", sub.getId());
        payload.put("billingAccountId", sub.getBillingAccountId());
        payload.put("userId", sub.getUserId());
        payload.put("companyId", sub.getCompanyId());
        payload.put("planId", sub.getPlanId());
        payload.put("status", sub.getStatus() != null ? sub.getStatus().name() : "CANCELED");
        payload.put("reason", reason);
        payload.put("canceledAt", sub.getCanceledAt() != null ? sub.getCanceledAt().toString() : LocalDateTime.now().toString());
        payload.put("actor", actor != null ? actor : "SYSTEM");

        return recordBillingEvent(
                EventType.SUBSCRIPTION_CANCELLED,
                "Subscription",
                sub.getId(),
                sub.getUserId(),
                resolveTenantId(sub.getCompanyId(), sub.getUserId()),
                payload
        );
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent publishSubscriptionExpired(SubscriptionEntity sub, String reason, String actor) {
        if (sub == null) return null;

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("subscriptionId", sub.getId());
        payload.put("billingAccountId", sub.getBillingAccountId());
        payload.put("userId", sub.getUserId());
        payload.put("companyId", sub.getCompanyId());
        payload.put("planId", sub.getPlanId());
        payload.put("status", "EXPIRED");
        payload.put("reason", reason);
        payload.put("expiredAt", LocalDateTime.now().toString());
        payload.put("actor", actor != null ? actor : "SYSTEM");

        return recordBillingEvent(
                EventType.SUBSCRIPTION_EXPIRED,
                "Subscription",
                sub.getId(),
                sub.getUserId(),
                resolveTenantId(sub.getCompanyId(), sub.getUserId()),
                payload
        );
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent publishSubscriptionPlanChanged(SubscriptionEntity sub,
                                                      Long oldPlanId,
                                                      Long newPlanId,
                                                      String oldPlanCode,
                                                      String newPlanCode,
                                                      BigDecimal proratedAmount,
                                                      String actor) {
        if (sub == null) return null;

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("subscriptionId", sub.getId());
        payload.put("billingAccountId", sub.getBillingAccountId());
        payload.put("userId", sub.getUserId());
        payload.put("companyId", sub.getCompanyId());
        payload.put("oldPlanId", oldPlanId);
        payload.put("newPlanId", newPlanId);
        payload.put("oldPlanCode", oldPlanCode);
        payload.put("newPlanCode", newPlanCode);
        payload.put("proratedAmount", proratedAmount != null ? proratedAmount.toPlainString() : "0.00");
        payload.put("actor", actor != null ? actor : "SYSTEM");

        return recordBillingEvent(
                EventType.SUBSCRIPTION_PLAN_CHANGED,
                "Subscription",
                sub.getId(),
                sub.getUserId(),
                resolveTenantId(sub.getCompanyId(), sub.getUserId()),
                payload
        );
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent publishPaymentConfirmed(PaymentTransactionEntity tx, String actor) {
        if (tx == null) return null;

        Long userId = (tx.getCustomerType() != PlanAudience.COMPANY) ? tx.getCustomerId() : null;
        Long companyId = (tx.getCustomerType() == PlanAudience.COMPANY) ? tx.getCustomerId() : null;

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("transactionId", tx.getId());
        payload.put("transactionNo", tx.getTransactionNo());
        payload.put("providerOrderId", tx.getProviderOrderId());
        payload.put("providerPaymentId", tx.getProviderPaymentId());
        payload.put("billingAccountId", tx.getBillingAccountId());
        payload.put("subscriptionId", tx.getSubscriptionId());
        payload.put("customerId", tx.getCustomerId());
        payload.put("customerType", tx.getCustomerType() != null ? tx.getCustomerType().name() : null);
        payload.put("amount", tx.getAmount() != null ? tx.getAmount().toPlainString() : "0.00");
        payload.put("currency", tx.getCurrency() != null ? tx.getCurrency() : "INR");
        payload.put("customerEmail", tx.getCustomerEmail());
        payload.put("verifiedAt", tx.getVerifiedAt() != null ? tx.getVerifiedAt().toString() : LocalDateTime.now().toString());
        payload.put("actor", actor != null ? actor : "SYSTEM");

        return recordBillingEvent(
                EventType.PAYMENT_CONFIRMED,
                "PaymentTransaction",
                tx.getId(),
                userId,
                resolveTenantId(companyId, userId),
                payload
        );
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent publishPaymentFailed(PaymentTransactionEntity tx, String failureReason, String actor) {
        if (tx == null) return null;

        Long userId = (tx.getCustomerType() != PlanAudience.COMPANY) ? tx.getCustomerId() : null;
        Long companyId = (tx.getCustomerType() == PlanAudience.COMPANY) ? tx.getCustomerId() : null;

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("transactionId", tx.getId());
        payload.put("transactionNo", tx.getTransactionNo());
        payload.put("providerOrderId", tx.getProviderOrderId());
        payload.put("billingAccountId", tx.getBillingAccountId());
        payload.put("customerId", tx.getCustomerId());
        payload.put("customerType", tx.getCustomerType() != null ? tx.getCustomerType().name() : null);
        payload.put("amount", tx.getAmount() != null ? tx.getAmount().toPlainString() : "0.00");
        payload.put("currency", tx.getCurrency() != null ? tx.getCurrency() : "INR");
        payload.put("failureReason", failureReason);
        payload.put("customerEmail", tx.getCustomerEmail());
        payload.put("failedAt", LocalDateTime.now().toString());
        payload.put("actor", actor != null ? actor : "SYSTEM");

        return recordBillingEvent(
                EventType.PAYMENT_FAILED,
                "PaymentTransaction",
                tx.getId(),
                userId,
                resolveTenantId(companyId, userId),
                payload
        );
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent publishRefundInitiated(RefundEntity refund, String actor) {
        if (refund == null) return null;

        Long userId = (refund.getCustomerType() != PlanAudience.COMPANY) ? refund.getCustomerId() : null;
        Long companyId = (refund.getCustomerType() == PlanAudience.COMPANY) ? refund.getCustomerId() : null;

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("refundId", refund.getId());
        payload.put("refundNo", refund.getRefundNo());
        payload.put("transactionId", refund.getTransactionId());
        payload.put("billingAccountId", refund.getBillingAccountId());
        payload.put("customerId", refund.getCustomerId());
        payload.put("amount", refund.getAmount() != null ? refund.getAmount().toPlainString() : "0.00");
        payload.put("currency", refund.getCurrency() != null ? refund.getCurrency() : "INR");
        payload.put("reason", refund.getReason());
        payload.put("actor", actor != null ? actor : "SYSTEM");

        return recordBillingEvent(
                EventType.REFUND_INITIATED,
                "Refund",
                refund.getId(),
                userId,
                resolveTenantId(companyId, userId),
                payload
        );
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent publishRefundCompleted(RefundEntity refund, String actor) {
        if (refund == null) return null;

        Long userId = (refund.getCustomerType() != PlanAudience.COMPANY) ? refund.getCustomerId() : null;
        Long companyId = (refund.getCustomerType() == PlanAudience.COMPANY) ? refund.getCustomerId() : null;

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("refundId", refund.getId());
        payload.put("refundNo", refund.getRefundNo());
        payload.put("transactionId", refund.getTransactionId());
        payload.put("billingAccountId", refund.getBillingAccountId());
        payload.put("customerId", refund.getCustomerId());
        payload.put("amount", refund.getAmount() != null ? refund.getAmount().toPlainString() : "0.00");
        payload.put("currency", refund.getCurrency() != null ? refund.getCurrency() : "INR");
        payload.put("providerRefundId", refund.getProviderRefundId());
        payload.put("status", refund.getStatus() != null ? refund.getStatus().name() : "COMPLETED");
        payload.put("completedAt", LocalDateTime.now().toString());
        payload.put("actor", actor != null ? actor : "SYSTEM");

        return recordBillingEvent(
                EventType.REFUND_COMPLETED,
                "Refund",
                refund.getId(),
                userId,
                resolveTenantId(companyId, userId),
                payload
        );
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent publishInvoiceFinalized(InvoiceEntity invoice, String actor) {
        if (invoice == null) return null;

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("invoiceId", invoice.getId());
        payload.put("invoiceNumber", invoice.getInvoiceNumber());
        payload.put("billingAccountId", invoice.getBillingAccountId());
        payload.put("userId", invoice.getUserId());
        payload.put("companyId", invoice.getCompanyId());
        payload.put("totalAmount", invoice.getTotalAmount() != null ? invoice.getTotalAmount().toPlainString() : "0.00");
        payload.put("currency", invoice.getCurrency() != null ? invoice.getCurrency() : "INR");
        payload.put("status", invoice.getStatus() != null ? invoice.getStatus().name() : "PAID");
        payload.put("dueDate", invoice.getDueDate() != null ? invoice.getDueDate().toString() : null);
        payload.put("actor", actor != null ? actor : "SYSTEM");

        Long userId = invoice.getUserId();
        Long companyId = invoice.getCompanyId();

        return recordBillingEvent(
                EventType.INVOICE_FINALIZED,
                "Invoice",
                invoice.getId(),
                userId,
                resolveTenantId(companyId, userId),
                payload
        );
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent publishEntitlementChanged(Long userId, Long companyId, String planCode, Map<String, Object> quotas, String actor) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("userId", userId);
        payload.put("companyId", companyId);
        payload.put("planCode", planCode);
        payload.put("quotas", quotas != null ? quotas : Map.of());
        payload.put("actor", actor != null ? actor : "SYSTEM");
        payload.put("updatedAt", LocalDateTime.now().toString());

        Long aggId = companyId != null ? companyId : (userId != null ? userId : 0L);
        return recordBillingEvent(
                EventType.ENTITLEMENT_CHANGED,
                "Entitlement",
                aggId,
                userId,
                resolveTenantId(companyId, userId),
                payload
        );
    }

    private OutboxEvent recordBillingEvent(EventType eventType,
                                           String aggregateType,
                                           Long aggregateId,
                                           Long userId,
                                           String tenantId,
                                           Map<String, Object> payload) {
        String correlationId = CorrelationContext.getCorrelationId();
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = UUID.randomUUID().toString();
        }

        OutboxEvent event = transactionalOutboxService.recordEvent(
                eventType,
                aggregateType,
                aggregateId != null ? aggregateId : 0L,
                userId,
                tenantId,
                correlationId,
                payload
        );

        log.info("Persisted transactional billing outbox event: eventId={}, eventType={}, aggregate={}#{}, tenantId={}",
                event.getEventId(), event.getEventType(), aggregateType, aggregateId, tenantId);
        return event;
    }

    private String resolveTenantId(Long companyId, Long userId) {
        if (companyId != null) {
            return "tenant_" + companyId;
        }
        if (userId != null) {
            return "user_" + userId;
        }
        return "system";
    }
}
