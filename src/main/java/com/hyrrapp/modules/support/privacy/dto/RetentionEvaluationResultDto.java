package com.hyrrapp.modules.support.privacy.dto;

import lombok.*;
import java.time.Instant;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RetentionEvaluationResultDto {

    private String policyId;
    private String policyName;
    private String resourceCategory;
    private String companyScope;
    private Integer retentionDurationDays;
    private String postRetentionAction;
    private Boolean isDryRun;
    private Integer eligibleRecordsCount;
    private Integer blockedByLegalHoldCount;
    private Integer exemptRecordsCount;
    private List<String> eligibleResourceIds;
    private List<String> blockedResourceIds;
    private String evaluationSummary;
    private Instant evaluatedAt;
}

