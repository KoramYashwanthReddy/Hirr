package com.hyrrapp.modules.support.security.operations.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RegisterEvidenceRequest {

    @NotBlank(message = "Title cannot be blank")
    private String title;

    private String description;

    @NotBlank(message = "Category cannot be blank")
    private String category;

    @NotBlank(message = "Control ID cannot be blank")
    private String controlId; // CTRL-AC-01, CTRL-IR-01, etc.

    private String relatedIncidentReference;
    private String relatedCampaignId;

    @NotBlank(message = "Source type cannot be blank")
    private String sourceType; // SYSTEM_GENERATED, FILE_UPLOAD, AUDIT_PLATFORM_RUN, CONFIG_AUDIT

    private String sourceRecordId;
    private String rawContentForChecksum; // If provided, SHA-256 computed from this
    private String explicitChecksum; // Or direct checksum
    private String fileName;
    private String classification; // PUBLIC, INTERNAL, CONFIDENTIAL, RESTRICTED
    private Long companyId;
}

