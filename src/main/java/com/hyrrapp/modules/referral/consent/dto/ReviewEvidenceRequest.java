package com.hyrrapp.modules.referral.consent.dto;

import com.hyrrapp.modules.referral.consent.model.EvidenceVerificationStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReviewEvidenceRequest {

    @NotNull(message = "decision is required")
    private EvidenceVerificationStatus decision;

    @Size(max = 2000, message = "reviewNotes must not exceed 2000 characters")
    private String reviewNotes;

    @Size(max = 128, message = "idempotencyKey must not exceed 128 characters")
    private String idempotencyKey;
}

