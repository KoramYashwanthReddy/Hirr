package com.hyrrapp.modules.referral.completeness.dto;

import com.hyrrapp.modules.referral.completeness.model.CompletenessEligibilityStatus;
import com.hyrrapp.modules.referral.completeness.model.ResumeCompletenessStatus;
import com.hyrrapp.modules.referral.completeness.model.ValidationTriggerSource;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResumeCompletenessValidationDto {
    private Long id;
    private String validationReference;
    private Long referralSubmissionId;
    private Long candidateUserId;
    private Long companyId;
    private Long jobId;
    private Long campaignId;
    private Long documentId;
    private Integer resumeVersion;
    private Long policyId;
    private Integer policyVersion;
    private String policyName;
    private ResumeCompletenessStatus completenessStatus;
    private CompletenessEligibilityStatus eligibilityStatus;
    private Integer passedRulesCount;
    private Integer failedRulesCount;
    private Integer warningRulesCount;
    private Integer blockingFailuresCount;
    private Boolean isCurrent;
    private Boolean isStale;
    private ValidationTriggerSource triggerSource;
    @Builder.Default
    private List<RuleValidationResultDto> ruleResults = new ArrayList<>();
    private LocalDateTime evaluatedAt;
}

