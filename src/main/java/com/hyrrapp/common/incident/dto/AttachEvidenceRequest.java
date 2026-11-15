package com.hyrrapp.common.incident.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AttachEvidenceRequest {

    @NotBlank(message = "Evidence type is required")
    private String evidenceType;

    @NotBlank(message = "Source is required")
    private String source;

    private String description;

    @NotBlank(message = "Payload content is required to compute SHA-256")
    private String payloadContent;

    private String storageReference;

    @Builder.Default
    private String sensitivityClassification = "RESTRICTED";
}

