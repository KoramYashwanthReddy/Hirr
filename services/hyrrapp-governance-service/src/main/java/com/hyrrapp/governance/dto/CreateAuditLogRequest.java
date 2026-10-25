package com.hyrrapp.governance.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateAuditLogRequest {
    private String eventRef;
    private Long actorId;
    @NotBlank
    private String actorEmail;
    private String actorRole;
    private Long targetId;
    private String targetEmail;
    @NotBlank
    private String action;
    private String category;
    private String resourceType;
    private String resourceId;
    @Builder.Default
    private String outcome = "SUCCESS";
    @Builder.Default
    private String severity = "INFO";
    private Long tenantId;
    private String correlationId;
    private String details;
    private String sanitizedMetadata;
    private String ipAddress;
}
