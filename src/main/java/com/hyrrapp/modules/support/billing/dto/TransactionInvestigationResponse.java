package com.hyrrapp.modules.support.billing.dto;

import lombok.*;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransactionInvestigationResponse {
    private Long id;
    private String investigationReference;
    private Long transactionId;
    private String transactionNo;
    private Long caseId;
    private String caseReference;
    private String category;
    private String status;
    private String priority;
    private String investigatorId;
    private String investigatorName;
    private String failureClassification;
    private String discrepancyType;
    private String findingsSummary;
    private String providerStatusSnapshot;
    private String resolutionSummary;
    private String resolutionOutcome;
    private String escalationDepartment;
    private LocalDateTime resolvedAt;
    private String resolvedBy;
    private Long version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

