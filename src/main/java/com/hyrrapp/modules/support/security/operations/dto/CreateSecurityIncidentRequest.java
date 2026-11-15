package com.hyrrapp.modules.support.security.operations.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateSecurityIncidentRequest {

    @NotBlank(message = "Title cannot be blank")
    private String title;

    private String description;

    @NotBlank(message = "Category cannot be blank")
    private String category;

    @NotBlank(message = "Severity cannot be blank")
    private String severity; // CRITICAL, HIGH, MEDIUM, LOW

    @NotBlank(message = "Priority cannot be blank")
    private String priority; // CRITICAL, HIGH, MEDIUM, LOW

    private String detectionSource; // Defaults to MANUAL_REPORT if null
    private String affectedSystems;
    private String affectedResources;
    private Long companyId;
    private String relatedAuditEventId;
}

