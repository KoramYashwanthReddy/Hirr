package com.hyrrapp.modules.referral.credits.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Request payload to mature a single pending referral credit award.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreditMaturationRequest {

    @NotBlank(message = "idempotencyKey is required")
    private String idempotencyKey;

    private String maturationNotes;
    private String correlationReference;
    private LocalDateTime evaluationTimestamp;
    private Boolean forceOverrideRetentionWindow;
    private Boolean fraudClearConfirmed;
}

