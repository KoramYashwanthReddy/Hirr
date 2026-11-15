package com.hyrrapp.modules.support.verification.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InitiateVerificationRequest {

    @NotNull(message = "Subject User ID is required")
    private Long subjectUserId;

    @NotBlank(message = "Operation ID is required")
    private String operationId;

    @NotBlank(message = "Target resource type is required")
    private String targetResourceType;

    @NotBlank(message = "Target resource ID is required")
    private String targetResourceId;

    @Builder.Default
    private String scopeType = "GLOBAL";

    private String scopeId;

    @Builder.Default
    private String verificationMethod = "EMAIL_OTP";
}

