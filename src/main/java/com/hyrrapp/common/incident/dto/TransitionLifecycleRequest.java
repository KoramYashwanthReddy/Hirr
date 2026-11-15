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
public class TransitionLifecycleRequest {

    @NotBlank(message = "Target status is required")
    private String targetStatus;

    @NotBlank(message = "Reason is required")
    private String reason;
}

