package com.hyrrapp.modules.referral.compensation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvaluateCompensationImpactRequest {

    private Long earlyTerminationId;

    private Long referralSubmissionId;

    private Long payableId;
}

