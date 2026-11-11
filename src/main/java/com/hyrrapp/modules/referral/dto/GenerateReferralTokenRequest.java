package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GenerateReferralTokenRequest {

    private Long jobId;

    private String idempotencyKey;

    @Builder.Default
    private Boolean reuseExistingActive = false;

    private String notes;

    // Module 14: Lifecycle & Expiration configuration
    private LocalDateTime expiresAt;

    private Integer validityDays;
}
