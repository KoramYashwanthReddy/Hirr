package com.hyrrapp.modules.support.technical.reproduction.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UploadEvidenceRequest {

    @NotBlank(message = "caseId is required")
    private String caseId;

    private String reportId;

    @NotBlank(message = "evidenceType is required")
    private String evidenceType;

    @NotBlank(message = "title is required")
    @Size(max = 255)
    private String title;

    private String description;

    private String contentPayload;

    private String attachmentId;

    private String fileName;

    private Long fileSize;

    private String mediaType;

    private String checksum;

    private String storagePath;

    @Builder.Default
    private String visibility = "INTERNAL_ONLY";

    @Builder.Default
    private Boolean isSensitive = false;
}

