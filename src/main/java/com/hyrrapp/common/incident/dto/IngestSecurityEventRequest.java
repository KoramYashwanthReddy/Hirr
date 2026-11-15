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
public class IngestSecurityEventRequest {

    @NotBlank(message = "Event type is required")
    private String eventType;

    @NotBlank(message = "Source component is required")
    private String sourceComponent;

    @Builder.Default
    private String severity = "MEDIUM";

    private Long actorId;

    private String actorEmail;

    private String actorRole;

    private Long companyId;

    private String resourceType;

    private String resourceId;

    private String detectionFingerprint;

    @Builder.Default
    private String outcome = "DETECTED";

    private String sanitizedMetadataJson;

    @Builder.Default
    private Boolean autoCorrelate = true;
}

