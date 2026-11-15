package com.hyrrapp.modules.support.technical.verification.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddRegressionEvidenceRequest {

    private Long planId;

    private Long criterionId;

    private String evidenceId;

    private String evidenceCategory;

    @NotBlank(message = "Title is required")
    private String title;

    private String description;

    private String evidenceSource;

    private String testOrBuildReference;

    private String appVersion;

    private String environment;

    private String testOutcome;

    private String payloadOrUrl;
}

