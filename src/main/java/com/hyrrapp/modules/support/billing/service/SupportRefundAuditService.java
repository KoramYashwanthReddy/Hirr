package com.hyrrapp.modules.support.billing.service;

import com.hyrrapp.modules.support.billing.dto.RefundAuditEventDto;

import java.util.List;

public interface SupportRefundAuditService {
    void logRefundEvent(Long refundRequestId, Long disputeId, String eventType,
                        String fromStatus, String toStatus, String actorId,
                        String actorName, String actionSummary, String metadataJson);

    List<RefundAuditEventDto> getRefundAuditEvents(Long refundRequestId);

    List<RefundAuditEventDto> getDisputeAuditEvents(Long disputeId);
}
