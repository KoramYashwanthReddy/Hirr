package com.hyrrapp.common.workflow.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TriggerVerificationRunRequest {
    private String targetEnvironment; // DEVELOPMENT, STAGING, PRODUCTION
    private String scope; // ALL, CUSTOMER, AGENT, LEAD, BILLING, AUDITOR
    private String notes;
}

