package com.hyrrapp.common.delivery.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApproveDeploymentRequest {

    @NotNull(message = "approved decision is required")
    private Boolean approved;

    private String notes;

    private String rejectionReason;
}

