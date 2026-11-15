package com.hyrrapp.common.processing.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClaimJobRequest {

    @NotBlank(message = "workerId is required")
    private String workerId;

    @Builder.Default
    private Integer leaseDurationSeconds = 60;
}

