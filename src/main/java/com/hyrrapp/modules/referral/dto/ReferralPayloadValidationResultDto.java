package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Result of a diagnostic referral payload validation sweep (Module 04).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralPayloadValidationResultDto {

    private boolean valid;
    private int evaluatedFieldCount;
    private String validationOutcome;
    private String candidateEmail;
    private String attributionChannel;
    private LocalDateTime evaluatedAt;
}

