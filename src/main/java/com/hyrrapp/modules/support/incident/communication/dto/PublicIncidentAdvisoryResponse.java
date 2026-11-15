package com.hyrrapp.modules.support.incident.communication.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PublicIncidentAdvisoryResponse {

    private String advisoryReference;
    private String title;
    private String messageBody;
    private String communicationType;
    private String serviceStatusImpact;
    private LocalDateTime publishedAt;
    private LocalDateTime estimatedNextUpdateAt;
    private Boolean isCorrected;
    private String correctionSummary;

    private String latestRecoveryStage;
    private String recoverySummary;
    private String mitigationsConfirmed;
    private String verificationStatus;
    private Boolean isEstimateExplicitlyUnknown;
    private LocalDateTime estimatedResolutionTime;

    private List<PublicServiceStatusItem> affectedServices;

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PublicServiceStatusItem {
        private String serviceName;
        private String serviceDisplayName;
        private String status;
        private String summary;
        private LocalDateTime lastReportedAt;
    }
}

