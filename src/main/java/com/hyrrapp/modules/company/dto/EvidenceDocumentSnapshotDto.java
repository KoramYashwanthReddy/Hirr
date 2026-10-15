package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvidenceDocumentSnapshotDto {

    private Long documentId;
    private String documentType;
    private Integer versionNumber;
    private String originalFileName;
    private Long fileSize;
    private String mimeType;
    private String checksum;
    private String validationStatus;
    private String status;
    private String uploadedByEmail;
    private LocalDateTime uploadedAt;
}
