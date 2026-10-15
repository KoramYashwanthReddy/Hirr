package com.hyrrapp.modules.company.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EvidenceMetadataResponse {

    private Long id;
    private Long caseId;
    private Long companyId;
    private String stageKey;
    private String documentType;
    private String evidenceCategory;
    private String originalFileName;
    private String storageReference;
    private String mimeType;
    private long fileSize;
    private String formattedFileSize;
    private String checksum;
    private String validationStatus;
    private String status;
    private Integer versionNumber;
    private Long parentDocumentId;
    private boolean archived;
    private LocalDateTime uploadedAt;
    private LocalDateTime reviewedAt;
    private String reviewNotes;
    private String downloadUrl;
    private String previewUrl;
}
