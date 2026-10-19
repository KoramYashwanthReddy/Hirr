package com.hyrrapp.modules.billing.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.email.dto.EmailResponse;
import com.hyrrapp.modules.billing.entity.*;

import java.util.Map;

public interface BillingNotificationService {

    void sendPaymentConfirmationNotification(PaymentTransactionEntity tx, InvoiceEntity invoice);

    void sendPaymentFailedNotification(PaymentTransactionEntity tx, String failureReason);

    void sendInvoiceIssuedNotification(InvoiceEntity invoice);

    void sendRenewalReminderNotification(SubscriptionEntity sub);

    void sendRenewalConfirmationNotification(SubscriptionEntity sub, PaymentTransactionEntity tx);

    void sendRenewalFailedNotification(SubscriptionEntity sub, String failureReason);

    void sendSubscriptionActivatedNotification(SubscriptionEntity sub);

    void sendSubscriptionUpdatedNotification(SubscriptionEntity sub, String oldPlanName, String newPlanName);

    void sendCancellationScheduledNotification(SubscriptionEntity sub, String reason);

    void sendCancellationCompletedNotification(SubscriptionEntity sub, String reason);

    void sendSubscriptionExpiredNotification(SubscriptionEntity sub);

    void sendGracePeriodStartedNotification(SubscriptionEntity sub, String gracePeriodEndDate);

    void sendRefundRequestedNotification(RefundEntity refund);

    void sendRefundProcessedNotification(RefundEntity refund);

    void sendRefundFailedNotification(RefundEntity refund, String failureReason);

    void sendDunningPaymentFailedNotification(com.hyrrapp.modules.billing.dunning.PaymentRecoveryCaseEntity recoveryCase);

    void sendDunningActionRequiredNotification(com.hyrrapp.modules.billing.dunning.PaymentRecoveryCaseEntity recoveryCase);

    void sendDunningPaymentRecoveredNotification(com.hyrrapp.modules.billing.dunning.PaymentRecoveryCaseEntity recoveryCase);

    void sendDunningFinalFailureNotification(com.hyrrapp.modules.billing.dunning.PaymentRecoveryCaseEntity recoveryCase);

    Map<String, Object> getBillingNotificationStats();

    PageResponse<EmailResponse> getFilteredBillingNotifications(String search, String type, String status, String resourceType, int page, int size);

    EmailResponse getBillingNotificationById(Long id);

    EmailResponse retryBillingNotification(Long id, String actorEmail);

    Map<String, Object> processScheduledRetries();
}
