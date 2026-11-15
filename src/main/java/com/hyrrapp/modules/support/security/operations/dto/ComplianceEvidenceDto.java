package com.hyrrapp.modules.support.security.operations.dto;

import lombok.*;

import java.time.OffsetDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ComplianceEvidenceDto {

    private Long id;
    private String evidenceId;
    private String title;
    private String description;
    private String category;
    private String controlId;
    private String relatedIncidentReference;
    private String relatedCampaignId;
    private String sourceType;
    private String sourceRecordId;
    private String storagePathOrUri;
    private String fileName;
    private String mimeType;
    private Long fileSizeBytes;
    private String sha256Checksum;
    private String classification;
    private String verificationStatus;
    private OffsetDateTime verifiedAt;
    private String verifiedBy;
    private String reviewRationale;
    private String collectedBy;
    private OffsetDateTime collectedAt;
    private OffsetDateTime expiresAt;
    private Long companyId;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}

