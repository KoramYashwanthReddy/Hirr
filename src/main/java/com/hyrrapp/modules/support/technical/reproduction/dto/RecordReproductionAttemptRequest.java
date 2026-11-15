package com.hyrrapp.modules.support.technical.reproduction.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecordReproductionAttemptRequest {

    @NotBlank(message = "outcome is required")
    private String outcome;

    private String environment;

    private String appVersion;

    private String attemptNotes;

    private String blockers;
}

