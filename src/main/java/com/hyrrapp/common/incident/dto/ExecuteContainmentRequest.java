package com.hyrrapp.common.incident.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExecuteContainmentRequest {

    @NotBlank(message = "Action type is required")
    private String actionType;

    @NotBlank(message = "Target type is required")
    private String targetType;

    @NotBlank(message = "Target identifier is required")
    private String targetIdentifier;

    private Long companyId;

    @NotBlank(message = "Reason is required")
    private String reason;

    private String expectedImpact;

    @Builder.Default
    private Boolean confirmed = true;
}

