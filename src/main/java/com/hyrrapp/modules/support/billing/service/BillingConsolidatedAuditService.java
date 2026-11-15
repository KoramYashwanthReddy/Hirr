package com.hyrrapp.modules.support.billing.service;

import com.hyrrapp.modules.support.billing.dto.BillingConsolidatedAuditDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;

public interface BillingConsolidatedAuditService {

    BillingConsolidatedAuditDto recordAuditEvent(
            Long billingCaseId,
            String caseReference,
            Long verificationId,
            String eventType,
            String fromStatus,
            String toStatus,
            String actorId,
            String actorName,
            String summary,
            String metadataJson);

    Page<BillingConsolidatedAuditDto> searchAuditEvents(
            Long billingCaseId,
            String eventType,
            String actorId,
            LocalDateTime startDate,
            LocalDateTime endDate,
            String query,
            Pageable pageable);

    List<BillingConsolidatedAuditDto> getAuditsByCaseId(Long billingCaseId);

    List<BillingConsolidatedAuditDto> getAuditsByVerificationId(Long verificationId);
}
