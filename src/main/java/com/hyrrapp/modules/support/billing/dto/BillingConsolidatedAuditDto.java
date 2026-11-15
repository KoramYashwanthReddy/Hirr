package com.hyrrapp.modules.support.billing.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BillingConsolidatedAuditDto {

    private Long id;
    private Long billingCaseId;
    private String caseReference;
    private Long verificationId;
    private String eventType;
    private String actorId;
    private String actorName;
    private String actionSummary;
    private String fromStatus;
    private String toStatus;
    private String metadataJson;
    private LocalDateTime createdAt;
}
