package com.hyrrapp.modules.support.billing.dto;

import lombok.*;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BillingInvestigationResponse {
    private Long id;
    private String investigationReference;
    private Long caseId;
    private String investigationType;
    private String diagnosticFindings;
    private String discrepancyDetails;
    private String recommendedAction;
    private Boolean correctiveActionExecuted;
    private String actionResultSummary;
    private String investigatorId;
    private String investigatorName;
    private LocalDateTime createdAt;
}

