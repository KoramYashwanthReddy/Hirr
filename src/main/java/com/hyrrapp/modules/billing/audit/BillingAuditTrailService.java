package com.hyrrapp.modules.billing.audit;

import com.hyrrapp.modules.billing.audit.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;

public interface BillingAuditTrailService {

    BillingAuditLogDto recordEvent(BillingAuditEventRequest request);

    BillingAuditLogDto getEventByEventId(String eventId);

    BillingAuditLogDto getEventById(Long id);

    Page<BillingAuditLogDto> searchEvents(
            String search,
            String action,
            String outcome,
            String severity,
            String eventCategory,
            Long billingAccountId,
            LocalDateTime startDate,
            LocalDateTime endDate,
            Pageable pageable
    );

    AuditResourceTimelineDto getResourceTimeline(String resourceType, String resourceId);

    AuditMetricsOverviewDto getMetricsOverview();

    byte[] exportAuditLogsCsv(
            String search,
            String action,
            String outcome,
            String severity,
            LocalDateTime startDate,
            LocalDateTime endDate,
            Authentication auth
    );

    Page<BillingAuditLogDto> getEventsByBillingAccount(Long billingAccountId, Pageable pageable);

    BillingAuditLogDto recordSubscriptionEvent(
            String action,
            String subscriptionId,
            Long billingAccountId,
            String summary,
            String diffJson,
            String correlationId
    );

    BillingAuditLogDto recordPaymentEvent(
            String action,
            String paymentOrderId,
            Long billingAccountId,
            AuditActionOutcome outcome,
            String summary,
            String metadataJson,
            String correlationId
    );

    BillingAuditLogDto recordRefundEvent(
            String action,
            String refundId,
            Long billingAccountId,
            AuditActionOutcome outcome,
            String reason,
            String summary,
            String metadataJson,
            String correlationId
    );

    BillingAuditLogDto recordInvoiceEvent(
            String action,
            String invoiceId,
            Long billingAccountId,
            String summary,
            String metadataJson,
            String correlationId
    );

    BillingAuditLogDto recordPlanPricingEvent(
            String action,
            String planId,
            String summary,
            String diffJson,
            String reason,
            String correlationId
    );

    BillingAuditLogDto recordSecurityEvent(
            String action,
            String targetEntity,
            String targetEntityId,
            AuditActionOutcome outcome,
            String severity,
            String summary,
            String reason,
            String ipAddress,
            String correlationId
    );
}
