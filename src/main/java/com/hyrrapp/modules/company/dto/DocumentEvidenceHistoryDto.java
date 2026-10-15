package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentEvidenceHistoryDto {

    private Long documentId;
    private Long caseId;
    private String documentType;
    private Integer currentVersion;
    private String originalFileName;
    private String checksum;
    private Long fileSize;
    private String mimeType;
    private String status;
    private String validationStatus;
    private String uploadedByEmail;
    private LocalDateTime uploadedAt;

    @Builder.Default
    private List<AuditTimelineEventDto> historyEvents = new ArrayList<>();

    @Builder.Default
    private List<EvidenceDocumentSnapshotDto> priorVersions = new ArrayList<>();
}
