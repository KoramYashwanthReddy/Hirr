package com.hyrrapp.modules.billing.risk.dto;

import com.hyrrapp.modules.billing.risk.RiskCaseResolution;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResolveCaseRequest {

    @NotNull(message = "resolution is required")
    private RiskCaseResolution resolution;

    @NotBlank(message = "resolutionReason is required")
    private String resolutionReason;

    private String notes;
}
