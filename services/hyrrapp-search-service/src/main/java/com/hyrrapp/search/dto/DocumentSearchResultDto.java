package com.hyrrapp.search.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Approved public/tenant-authorized result DTO for Recruitment Document search hits (Module 20).
 * Excludes internal fields such as fileChecksum, ownerId, and raw OpenSearch metadata.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentSearchResultDto {
    private Long id;
    private String title;
    private String documentCategory;
    private String originalFilename;
    private String mimeType;
    private Long fileSize;
    private String verificationStatus;
    private Long companyId;
    private Long candidateId;
    @Builder.Default
    private Boolean isActive = true;
    private LocalDateTime updatedAt;
    private Double score;
}
