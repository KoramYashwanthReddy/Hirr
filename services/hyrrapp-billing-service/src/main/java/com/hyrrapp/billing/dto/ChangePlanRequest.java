package com.hyrrapp.billing.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChangePlanRequest {
    private Long companyId;

    @NotBlank(message = "New plan code is required")
    private String newPlanCode;

    @Builder.Default
    private boolean immediate = true;
}

