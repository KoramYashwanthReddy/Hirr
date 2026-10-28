package com.hyrrapp.modules.jobs.authenticity.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobRiskOverrideRequest {
    @NotBlank(message = "Override reason is mandatory")
    private String reason;
}
