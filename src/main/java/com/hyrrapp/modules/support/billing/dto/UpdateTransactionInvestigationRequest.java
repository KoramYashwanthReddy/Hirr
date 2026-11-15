package com.hyrrapp.modules.support.billing.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateTransactionInvestigationRequest {
    private String status;
    private String priority;
    private String failureClassification;
    private String discrepancyType;
    private String findingsSummary;
    private Long caseId;
}

