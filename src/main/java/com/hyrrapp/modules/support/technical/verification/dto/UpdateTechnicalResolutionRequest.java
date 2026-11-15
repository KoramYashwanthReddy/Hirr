package com.hyrrapp.modules.support.technical.verification.dto;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateTechnicalResolutionRequest {

    private String title;

    private String technicalSummary;

    private String proposedFixDescription;

    private String rootCauseReference;

    private String affectedComponent;

    private String affectedEnvironment;

    private String affectedVersion;

    private String fixVersion;

    private String implementationReference;

    private String responsibleTeam;
}

