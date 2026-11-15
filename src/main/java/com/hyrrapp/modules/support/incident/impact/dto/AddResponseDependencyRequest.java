package com.hyrrapp.modules.support.incident.impact.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddResponseDependencyRequest {

    @NotNull(message = "Request ID is required")
    private Long requestId;

    @NotNull(message = "Prerequisite request ID (dependsOnRequestId) is required")
    private Long dependsOnRequestId;
}

