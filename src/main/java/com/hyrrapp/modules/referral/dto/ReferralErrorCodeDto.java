package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Standardized referral error code contract specification (Module 04).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralErrorCodeDto {

    private String code;
    private int httpStatus;
    private String statusName;
    private String category;
    private String description;
    private String remediationAdvice;
}

