package com.hyrrapp.modules.referral.credits.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MatureReferralCreditAwardRequest {

    @NotBlank
    private String creditAwardReference;

    private Long companyId;

    private LocalDateTime evaluationTimestamp;

    private Boolean employmentStillActive;

    private Boolean retentionSatisfied;

    private Boolean fraudClear;

    private String maturationCorrelationRef;

    @NotBlank
    private String idempotencyKey;
}

