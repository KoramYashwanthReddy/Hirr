package com.hyrrapp.modules.support.technical.verification.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReopenResolutionRequest {

    private String triggerType;

    @NotBlank(message = "Reopen reason is required")
    private String reason;

    private String failedCriteriaSummary;
}

