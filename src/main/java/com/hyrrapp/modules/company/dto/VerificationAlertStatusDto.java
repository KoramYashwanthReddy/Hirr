package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Operational threshold evaluation DTO for Company Verification alerting (Module 29).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VerificationAlertStatusDto {

    private String systemStatus;
    private int triggeredCount;
    private List<AlertRuleEvaluation> evaluations;
    private LocalDateTime evaluatedAt;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AlertRuleEvaluation {
        private String ruleName;
        private String status; // "OK", "TRIGGERED"
        private String severity; // "INFO", "WARNING", "CRITICAL"
        private String thresholdDescription;
        private Object currentValue;
        private String recommendedResponse;
    }
}
