package com.hyrrapp.common.closure.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExecuteReleaseGateCheckRequest {
    @NotBlank(message = "Gate ID is required")
    private String gateId;

    private Boolean passed;

    private String evidence;
}

