package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralReadinessVerificationResultDto {
    private String verificationId;
    private LocalDateTime executionTimestamp;
    private String status;
    private int checkedComponents;
    private int verifiedComponents;
    private int evaluatedModules;
    private int evaluatedRisks;
    private int openFindings;
    private List<String> verificationMessages;
    private boolean readyForModule02;
}

