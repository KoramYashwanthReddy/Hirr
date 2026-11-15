package com.hyrrapp.modules.support.technical.verification.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RejectResolutionRequest {

    @NotBlank(message = "Rejection reason is required")
    private String rejectionReason;

    private String failedCriteriaSummary;
}

