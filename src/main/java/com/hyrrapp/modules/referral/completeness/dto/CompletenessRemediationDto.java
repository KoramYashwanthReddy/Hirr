package com.hyrrapp.modules.referral.completeness.dto;

import com.hyrrapp.modules.referral.completeness.model.CompletenessEligibilityStatus;
import com.hyrrapp.modules.referral.completeness.model.CompletenessRuleSeverity;
import com.hyrrapp.modules.referral.completeness.model.ResumeCompletenessStatus;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompletenessRemediationDto {
    private Long referralSubmissionId;
    private Long candidateUserId;
    private Long documentId;
    private ResumeCompletenessStatus completenessStatus;
    private CompletenessEligibilityStatus eligibilityStatus;
    private boolean canSubmitReferral;
    private String summaryMessage;

    @Builder.Default
    private List<RemediationItemDto> blockingIssues = new ArrayList<>();

    @Builder.Default
    private List<RemediationItemDto> warnings = new ArrayList<>();

    @Builder.Default
    private List<RemediationItemDto> informational = new ArrayList<>();

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class RemediationItemDto {
        private String ruleCode;
        private String ruleName;
        private CompletenessRuleSeverity severity;
        private String fieldName;
        private String guidance;
        private String expectedCondition;
        private String actualValue;
    }
}

