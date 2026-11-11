package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.ConflictResolutionDecision;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResolveAttributionConflictRequest {

    @NotNull(message = "Resolution decision is required")
    private ConflictResolutionDecision decision;

    @NotBlank(message = "Resolution reason code is required")
    @Size(max = 64, message = "Reason code must not exceed 64 characters")
    private String reasonCode;

    @NotBlank(message = "Resolution justification is required")
    @Size(max = 1000, message = "Justification must not exceed 1000 characters")
    private String justification;

    private Long expectedVersion;

    private String idempotencyKey;
}

