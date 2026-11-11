package com.hyrrapp.modules.fraudgovernance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FraudRuleVersionDetailDto {
    private FraudRuleDefinitionDto ruleDefinition;
    private FraudRuleVersionDto version;
    private List<FraudRuleVersionDto> versionHistory;
    private List<RuleValidationResultDto> validationRuns;
    private List<RuleApprovalDto> approvals;
    private List<RuleActivationDto> activations;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RuleApprovalDto {
        private Long id;
        private Long approverUserId;
        private String decision;
        private String decisionNotes;
        private java.time.LocalDateTime decidedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RuleActivationDto {
        private Long id;
        private Long ruleVersionId;
        private Long previousVersionId;
        private String activationType;
        private Long activatedByUserId;
        private String reason;
        private java.time.LocalDateTime activatedAt;
    }
}

