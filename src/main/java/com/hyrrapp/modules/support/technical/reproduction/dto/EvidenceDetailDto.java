package com.hyrrapp.modules.support.technical.reproduction.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvidenceDetailDto {
    private String evidenceId;
    private String caseId;
    private String reportId;
    private String evidenceType;
    private String title;
    private String description;
    private String contentPayload;
    private String attachmentId;
    private String fileName;
    private Long fileSize;
    private String mediaType;
    private String checksum;
    private String storagePath;
    private String visibility;
    private Boolean isSensitive;
    private String sanitizationStatus;
    private String verificationStatus;
    private String lifecycleStatus;
    private String reviewedBy;
    private LocalDateTime reviewedAt;
    private String authorId;
    private String authorName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long version;
}

