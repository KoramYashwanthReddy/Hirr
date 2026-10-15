package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.VerificationDocumentStatus;
import com.hyrrapp.modules.company.entity.VerificationDocumentType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VerificationDocumentResponse {

    private Long id;
    private Long caseId;
    private Long companyId;
    private String stageKey;
    private VerificationDocumentType documentType;
    private String evidenceCategory;
    private String originalFileName;
    private String storageReference;
    private String mimeType;
    private Long fileSize;
    private String fileSizeFormatted;
    private String checksum;
    private String validationStatus;
    private VerificationDocumentStatus status;
    private LocalDateTime uploadedAt;
    private String uploadedByEmail;
    private LocalDateTime reviewedAt;
    private String reviewedByEmail;
    private String reviewNotes;
    private Integer versionNumber;
    private Long parentDocumentId;
    private boolean archived;
    private String downloadUrl;
    private String previewUrl;
}
