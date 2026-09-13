package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyOnboardingResponse {
    private Long companyId;
    private boolean profileCompleted;
    private boolean verificationCompleted;
    private boolean teamInvited;
    private boolean firstJobCreated;
    private boolean workflowConfigured;
    private boolean notificationsConfigured;
    private int progressPercentage;
}
