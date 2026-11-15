package com.hyrrapp.modules.support.trustsafety.service;

import com.hyrrapp.modules.support.trustsafety.dto.InvestigationAuditDto;

import java.util.List;

public interface TrustSafetyAuditService {

    void recordAuditEvent(
            Long investigationId,
            String investigationReference,
            String eventType,
            String fromStatus,
            String toStatus,
            String actorId,
            String actorName,
            String actionSummary,
            String metadataJson
    );

    List<InvestigationAuditDto> getAuditsByInvestigationId(Long investigationId);

    List<InvestigationAuditDto> getAuditsByInvestigationReference(String investigationReference);
}

