package com.hyrrapp.modules.support.improvement.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewProcessProposalRequest {

    @NotBlank(message = "decision is required")
    private String decision; // APPROVED, REJECTED, CONDITIONS_REQUIRED

    @NotBlank(message = "decisionReason is required")
    private String decisionReason;

    private String conditions;
}

