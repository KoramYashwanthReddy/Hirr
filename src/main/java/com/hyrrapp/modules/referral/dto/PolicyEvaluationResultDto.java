package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.PolicyEvaluationOutcome;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PolicyEvaluationResultDto {

    private Long campaignId;
    private String campaignCode;
    private Long policyVersionId;
    private String policyCode;
    private Integer policyVersionNumber;
    private PolicyEvaluationOutcome outcome;
    private boolean eligible;
    private LocalDateTime checkedAt;

    @Builder.Default
    private List<PolicyCheckItemDto> checks = new ArrayList<>();

    @Builder.Default
    private List<String> blockingReasonCodes = new ArrayList<>();
}

