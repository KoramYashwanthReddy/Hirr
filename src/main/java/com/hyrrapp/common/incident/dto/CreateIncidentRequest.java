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
public class CreateIncidentRequest {

    @NotBlank(message = "Title is required")
    private String title;

    private String description;

    @NotBlank(message = "Category is required")
    private String category;

    @Builder.Default
    private String severity = "SEV-3";

    @Builder.Default
    private String confidenceLevel = "MEDIUM";

    @NotBlank(message = "Detection source is required")
    private String detectionSource;

    private String detectionFingerprint;

    private Long companyId;

    private String assignedOwner;

    private String incidentResponseTeam;

    private String affectedServices;

    private String affectedTenants;

    private String affectedDataCategories;
}

