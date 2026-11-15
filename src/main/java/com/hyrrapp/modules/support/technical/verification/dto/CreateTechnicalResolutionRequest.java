package com.hyrrapp.modules.support.technical.verification.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateTechnicalResolutionRequest {

    private String caseId;

    private Long problemId;

    private String handoffId;

    private Long correctiveActionId;

    @NotBlank(message = "Title is required")
    private String title;

    private String technicalSummary;

    @NotBlank(message = "Proposed fix description is required")
    private String proposedFixDescription;

    private String rootCauseReference;

    private String affectedComponent;

    private String affectedEnvironment;

    private String affectedVersion;

    private String fixVersion;

    private String implementationReference;

    private String responsibleTeam;
}

