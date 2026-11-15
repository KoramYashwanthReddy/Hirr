package com.hyrrapp.modules.support.verification.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VerificationPolicyDto {
    private String policyId;
    private String operationId;
    private String operationName;
    private String description;
    private String riskLevel;
    private String requiredAssuranceLevel;
    private List<String> supportedVerificationMethods;
    private int challengeTtlSeconds;
    private int maxAttempts;
    private boolean singleUseRequired;
    private String status;
}

