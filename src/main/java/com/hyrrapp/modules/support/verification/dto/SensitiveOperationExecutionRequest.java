package com.hyrrapp.modules.support.verification.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SensitiveOperationExecutionRequest {

    @NotBlank(message = "Operation ID is required")
    private String operationId;

    @NotBlank(message = "Verification challenge ID is required")
    private String verificationChallengeId;

    @NotBlank(message = "Target resource type is required")
    private String targetResourceType;

    @NotBlank(message = "Target resource ID is required")
    private String targetResourceId;

    @Builder.Default
    private String scopeType = "GLOBAL";

    private String scopeId;

    private Map<String, Object> parameters;
}

