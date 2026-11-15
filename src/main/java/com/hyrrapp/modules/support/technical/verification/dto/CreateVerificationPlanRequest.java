package com.hyrrapp.modules.support.technical.verification.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateVerificationPlanRequest {

    @NotBlank(message = "Title is required")
    private String title;

    private String objective;

    private String scope;

    private String verificationMethod;

    private String environment;

    private String targetVersion;

    private String preconditions;

    private String responsibleVerifierId;

    private String responsibleVerifierName;
}

