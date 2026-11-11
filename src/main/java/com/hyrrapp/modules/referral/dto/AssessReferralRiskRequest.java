package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssessReferralRiskRequest {
    private String activityType;
    private String activityReference;
    private String idempotencyKey;
    private String note;
}

