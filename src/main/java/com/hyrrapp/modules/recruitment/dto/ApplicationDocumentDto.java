package com.hyrrapp.modules.recruitment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.recruitment.enums.DocumentVerificationStatus;
import com.hyrrapp.modules.recruitment.enums.RecruitmentDocumentCategory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApplicationDocumentDto {

    private Long id;
    private Long applicationId;
    private Long companyId;
    private Long candidateId;
    private Long userDocumentId;
    private RecruitmentDocumentCategory documentCategory;
    private String originalFilename;
    private String mimeType;
    private Long fileSize;
    private String fileChecksum;
    private DocumentVerificationStatus verificationStatus;
    private Long verifiedByUserId;
    private LocalDateTime verifiedAt;
    private String verificationNotes;
    private Boolean isActive;
    private String downloadUrl;
    private String previewUrl;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

