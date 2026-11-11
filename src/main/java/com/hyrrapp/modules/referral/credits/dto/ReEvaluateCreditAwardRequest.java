package com.hyrrapp.modules.referral.credits.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReEvaluateCreditAwardRequest {

    private String creditAwardReference;
    private String reEvaluationNotes;

    @NotBlank(message = "idempotencyKey is required")
    private String idempotencyKey;
}

