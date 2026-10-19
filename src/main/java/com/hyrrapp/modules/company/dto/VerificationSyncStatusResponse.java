package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VerificationSyncStatusResponse {

    private Long caseId;
    private String caseNumber;
    private Long companyId;
    private String companyName;
    private String authoritativeStatus;
    private String companyVerificationStatus;
    private String companyVerification;
    private String companyOperationalStatus;
    private boolean onboardingCompleted;
    private String syncStatus;
    private LocalDateTime lastSyncedAt;
    private boolean inSync;
    private Long aggregateVersion;
    private boolean recruitmentEligible;
    private String syncMessage;
}
