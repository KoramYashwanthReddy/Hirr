package com.hyrrapp.modules.support.technical.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InitiateHandoffRequest {

    private String toEngineerId;

    private String toEngineerName;

    private String toTeamId;

    private String toTeamName;

    @NotBlank(message = "Handoff reason is required")
    private String reason;

    private String investigationSummary;

    private String outstandingQuestions;
}

