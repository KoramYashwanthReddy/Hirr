package com.hyrrapp.modules.referral.credits.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RejectCreditAwardRequest {

    private String creditAwardReference;

    @NotBlank(message = "rejectionReason is required")
    private String rejectionReason;

    @NotBlank(message = "idempotencyKey is required")
    private String idempotencyKey;
}

