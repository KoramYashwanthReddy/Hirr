package com.hyrrapp.modules.resumeintelligence.monitoring.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumeProcessingRetryRequest {

    @NotBlank(message = "Operational justification / reason is required for administrative retry")
    private String reason;

    @Builder.Default
    private Boolean resetFailedStagesOnly = true;

    @Builder.Default
    private Boolean confirmed = false;
}

