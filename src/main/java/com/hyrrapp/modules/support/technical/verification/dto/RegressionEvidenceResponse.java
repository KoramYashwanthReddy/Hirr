package com.hyrrapp.modules.support.technical.verification.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RegressionEvidenceResponse {

    private Long id;
    private String evidenceReference;
    private Long resolutionId;
    private Long planId;
    private Long criterionId;
    private String evidenceId;
    private String evidenceCategory;
    private String title;
    private String description;
    private String evidenceSource;
    private String testOrBuildReference;
    private String appVersion;
    private String environment;
    private String testOutcome;
    private String payloadOrUrl;
    private String reviewStatus;
    private String reviewNotes;
    private String reviewedById;
    private String reviewedByName;
    private LocalDateTime reviewedAt;
    private String submittedById;
    private String submittedByName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

