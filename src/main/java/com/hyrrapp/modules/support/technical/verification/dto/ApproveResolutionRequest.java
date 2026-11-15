package com.hyrrapp.modules.support.technical.verification.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApproveResolutionRequest {

    @NotBlank(message = "Approval rationale is required")
    private String rationale;

    private String conditionsOrLimitations;

    @Builder.Default
    private Boolean syncProblemAndCase = true;
}

