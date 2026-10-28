package com.hyrrapp.modules.recruitment.dto;

import com.hyrrapp.modules.recruitment.enums.HiringDecisionStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HiringDecisionOverrideRequest {

    @NotNull(message = "New decision status is required")
    private HiringDecisionStatus newDecision;

    @NotBlank(message = "Override reason is required")
    private String overrideReason;

    private String notes;
}
