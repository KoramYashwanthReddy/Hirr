package com.hyrrapp.modules.referral.credits.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Request payload to expire an available referral credit award.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreditExpirationRequest {

    @NotBlank(message = "idempotencyKey is required")
    private String idempotencyKey;

    private String expirationNotes;
    private LocalDateTime evaluationTimestamp;
    private Boolean forceOverrideExpirationWindow;
}

