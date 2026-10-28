package com.hyrrapp.modules.recruitment.dto;

import com.hyrrapp.modules.recruitment.enums.HiringDecisionStatus;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HiringDecisionRequest {

    @NotNull(message = "Application ID is required")
    private Long applicationId;

    @NotNull(message = "Decision status is required")
    private HiringDecisionStatus decision;

    private String recommendation;

    private String rationale;

    private String notes;

    @Builder.Default
    private Boolean requiresApproval = false;

    private Long approverId;
}
