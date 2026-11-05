package com.hyrrapp.modules.billing.outbox;

import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.automation.service.OutboxConsumerDeduplicationService;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.service.BillingNotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;

/**
 * Idempotent downstream consumer for billing outbox domain events.
 *
 * Guarantees:
 * - At-least-once deliveries do not cause duplicate notifications or duplicate financial side-effects.
 * - Idempotency enforced via OutboxConsumerDeduplicationService (backed by outbox_consumer_inbox).
 * - Processing failures are isolated: an email or notification failure never rolls back the business transaction.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class BillingDomainEventConsumer {

    private final OutboxConsumerDeduplicationService deduplicationService;
    private final BillingNotificationService notificationService;
    private final SubscriptionRepository subscriptionRepository;
    private final PaymentTransactionRepository transactionRepository;
    private final RefundRepository refundRepository;
    private final InvoiceRepository invoiceRepository;

    private static final String CONSUMER_NAME = "BillingDomainEventConsumer";

    @EventListener
    public void handleBillingDomainEvent(DomainEvent event) {
        if (event == null || event.getEventType() == null) {
            return;
        }

        if (!isBillingEventType(event.getEventType())) {
            return;
        }

        String eventId = event.getEventId();
        String tenantId = event.getTenantId();

        deduplicationService.executeIfNew(eventId, CONSUMER_NAME, tenantId, () -> {
            try {
                processEvent(event);
            } catch (Exception ex) {
                log.error("Error processing billing domain event eventId={}, type={}: {}",
                        eventId, event.getEventType(), ex.getMessage(), ex);
            }
        });
    }

    private void processEvent(DomainEvent event) {
        Map<String, Object> payload = event.getPayload();
        EventType eventType = event.getEventType();

        switch (eventType) {
            case PAYMENT_CONFIRMED -> {
                Long txId = event.getAggregateId();
                if (txId != null && txId > 0) {
                    Optional<PaymentTransactionEntity> txOpt = transactionRepository.findById(txId);
                    if (txOpt.isPresent()) {
                        PaymentTransactionEntity tx = txOpt.get();
                        InvoiceEntity invoice = null;
                        if (payload != null && payload.get("invoiceId") != null) {
                            try {
                                Long invId = Long.parseLong(payload.get("invoiceId").toString());
                                invoice = invoiceRepository.findById(invId).orElse(null);
                            } catch (Exception ignored) {}
                        }
                        notificationService.sendPaymentConfirmationNotification(tx, invoice);
                        log.info("BillingDomainEventConsumer: Dispatched payment confirmation notification for txId={}", txId);
                    }
                }
            }

            case PAYMENT_FAILED -> {
                Long txId = event.getAggregateId();
                if (txId != null && txId > 0) {
                    Optional<PaymentTransactionEntity> txOpt = transactionRepository.findById(txId);
                    if (txOpt.isPresent()) {
                        String failureReason = payload != null ? (String) payload.get("failureReason") : "Payment processing failed";
                        notificationService.sendPaymentFailedNotification(txOpt.get(), failureReason);
                        log.info("BillingDomainEventConsumer: Dispatched payment failed notification for txId={}", txId);
                    }
                }
            }

            case SUBSCRIPTION_ACTIVATED -> {
                Long subId = event.getAggregateId();
                if (subId != null && subId > 0) {
                    subscriptionRepository.findById(subId).ifPresent(sub -> {
                        notificationService.sendSubscriptionActivatedNotification(sub);
                        log.info("BillingDomainEventConsumer: Dispatched subscription activated notification for subId={}", subId);
                    });
                }
            }

            case SUBSCRIPTION_RENEWED -> {
                Long subId = event.getAggregateId();
                if (subId != null && subId > 0) {
                    subscriptionRepository.findById(subId).ifPresent(sub -> {
                        PaymentTransactionEntity tx = null;
                        if (payload != null && payload.get("transactionId") != null) {
                            try {
                                Long txId = Long.parseLong(payload.get("transactionId").toString());
                                tx = transactionRepository.findById(txId).orElse(null);
                            } catch (Exception ignored) {}
                        }
                        notificationService.sendRenewalConfirmationNotification(sub, tx);
                        log.info("BillingDomainEventConsumer: Dispatched renewal confirmation notification for subId={}", subId);
                    });
                }
            }

            case SUBSCRIPTION_CANCELLED -> {
                Long subId = event.getAggregateId();
                if (subId != null && subId > 0) {
                    subscriptionRepository.findById(subId).ifPresent(sub -> {
                        String reason = payload != null ? (String) payload.get("reason") : "Cancellation requested";
                        notificationService.sendCancellationCompletedNotification(sub, reason);
                        log.info("BillingDomainEventConsumer: Dispatched cancellation notification for subId={}", subId);
                    });
                }
            }

            case SUBSCRIPTION_EXPIRED -> {
                Long subId = event.getAggregateId();
                if (subId != null && subId > 0) {
                    subscriptionRepository.findById(subId).ifPresent(sub -> {
                        notificationService.sendSubscriptionExpiredNotification(sub);
                        log.info("BillingDomainEventConsumer: Dispatched subscription expired notification for subId={}", subId);
                    });
                }
            }

            case SUBSCRIPTION_PLAN_CHANGED -> {
                Long subId = event.getAggregateId();
                if (subId != null && subId > 0) {
                    subscriptionRepository.findById(subId).ifPresent(sub -> {
                        String oldPlan = payload != null && payload.get("oldPlanCode") != null ? (String) payload.get("oldPlanCode") : "Previous Plan";
                        String newPlan = payload != null && payload.get("newPlanCode") != null ? (String) payload.get("newPlanCode") : "New Plan";
                        notificationService.sendSubscriptionUpdatedNotification(sub, oldPlan, newPlan);
                        log.info("BillingDomainEventConsumer: Dispatched plan change notification for subId={}", subId);
                    });
                }
            }

            case REFUND_COMPLETED -> {
                Long refundId = event.getAggregateId();
                if (refundId != null && refundId > 0) {
                    refundRepository.findById(refundId).ifPresent(refund -> {
                        notificationService.sendRefundProcessedNotification(refund);
                        log.info("BillingDomainEventConsumer: Dispatched refund completed notification for refundId={}", refundId);
                    });
                }
            }

            case INVOICE_FINALIZED -> {
                Long invoiceId = event.getAggregateId();
                if (invoiceId != null && invoiceId > 0) {
                    invoiceRepository.findById(invoiceId).ifPresent(invoice -> {
                        notificationService.sendInvoiceIssuedNotification(invoice);
                        log.info("BillingDomainEventConsumer: Dispatched invoice issued notification for invoiceId={}", invoiceId);
                    });
                }
            }

            default -> log.debug("BillingDomainEventConsumer: No specific action for eventType={}", eventType);
        }
    }

    private boolean isBillingEventType(EventType eventType) {
        return switch (eventType) {
            case PAYMENT_CONFIRMED, PAYMENT_FAILED,
                 SUBSCRIPTION_ACTIVATED, SUBSCRIPTION_RENEWED,
                 SUBSCRIPTION_CANCELLED, SUBSCRIPTION_EXPIRED,
                 SUBSCRIPTION_PLAN_CHANGED,
                 REFUND_INITIATED, REFUND_COMPLETED,
                 INVOICE_FINALIZED, CREDIT_LEDGER_ENTRY_POSTED,
                 ENTITLEMENT_CHANGED -> true;
            default -> false;
        };
    }
}
