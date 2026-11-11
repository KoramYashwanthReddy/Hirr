package com.hyrrapp.modules.referral.credits.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApproveCreditAwardRequest {

    private String creditAwardReference;
    private String approvalNotes;

    @NotBlank(message = "idempotencyKey is required")
    private String idempotencyKey;
}

