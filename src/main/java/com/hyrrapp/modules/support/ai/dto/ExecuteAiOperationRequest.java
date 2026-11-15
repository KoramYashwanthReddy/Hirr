package com.hyrrapp.modules.support.ai.dto;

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
public class ExecuteAiOperationRequest {

    @NotBlank(message = "operationType is required")
    private String operationType;

    @NotBlank(message = "prompt is required")
    private String prompt;

    private String systemInstruction;

    private String preferredProviderId;

    private String modelIdentifier;

    @Builder.Default
    private String dataClassification = "INTERNAL"; // PUBLIC, INTERNAL, CONFIDENTIAL, RESTRICTED

    private String companyId;

    private Map<String, Object> parameters;
}

