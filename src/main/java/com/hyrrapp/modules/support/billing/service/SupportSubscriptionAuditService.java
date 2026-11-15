package com.hyrrapp.modules.support.billing.service;

import com.hyrrapp.modules.support.billing.dto.SubscriptionAuditEventDto;

import java.util.List;

public interface SupportSubscriptionAuditService {

    void logSubscriptionEvent(
            Long subscriptionId,
            Long planChangeRequestId,
            Long reconciliationId,
            Long discrepancyId,
            String eventType,
            String fromStatus,
            String toStatus,
            String actorId,
            String actorName,
            String actionSummary,
            String metadataJson
    );

    List<SubscriptionAuditEventDto> getAuditEventsForSubscription(Long subscriptionId);

    List<SubscriptionAuditEventDto> getAuditEventsForPlanChange(Long planChangeRequestId);

    List<SubscriptionAuditEventDto> getAuditEventsForReconciliation(Long reconciliationId);
}
