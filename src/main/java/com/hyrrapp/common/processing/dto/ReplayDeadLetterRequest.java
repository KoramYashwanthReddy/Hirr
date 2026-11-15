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
public class ReplayDeadLetterRequest {

    @NotBlank(message = "reason is required for audit trail")
    private String reason;

    private Boolean forceReplay;
}

