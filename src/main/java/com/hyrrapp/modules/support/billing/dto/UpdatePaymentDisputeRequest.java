package com.hyrrapp.modules.support.billing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdatePaymentDisputeRequest {
    private String status;
    private String priority;
    private String assignedInvestigatorId;
    private String assignedInvestigatorName;
    private String findingsSummary;
}
