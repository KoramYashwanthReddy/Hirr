package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.CreditPolicyStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreditPolicyValidationResultDto {
    private Long policyId;
    private String pricingReference;
    private String policyCode;
    private Integer policyVersion;
    private boolean valid;
    private CreditPolicyStatus resultingStatus;
    private List<String> errors;
    private List<String> warnings;
}

