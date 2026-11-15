package com.hyrrapp.common.incident.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SecurityEventDto {
    private Long id;
    private String eventId;
    private String eventType;
    private Instant eventTimestamp;
    private String sourceComponent;
    private String severity;
    private Long actorId;
    private String actorEmail;
    private String actorRole;
    private Long companyId;
    private String resourceType;
    private String resourceId;
    private String detectionFingerprint;
    private String outcome;
    private String sanitizedMetadataJson;
    private Boolean processed;
    private Instant createdAt;
}

