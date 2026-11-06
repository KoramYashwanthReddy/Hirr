package com.hyrrapp.modules.resumeintelligence.versioning.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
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
public class ResumeVersionDto {

    private Long id;
    private Long candidateId;
    private Long documentId;
    private Long rootDocumentId;
    private Integer versionNumber;
    private Boolean isCurrent;
    private String fileName;
    private Long fileSize;
    private String fileChecksum;
    private String mimeType;
    private String processingStatus;
    private String provenanceType;
    private Long parentVersionId;
    private String changeSummary;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // Associated status indicators
    private String extractionStatus;
    private String parsingStatus;
    private String layoutProfile;
    private String layoutCompatibilityStatus;
    private Integer sectionsCount;
    private String contactStatus;
    private String experienceStatus;
    private Integer experienceRecordsCount;
    private String qualificationsStatus;
    private Integer educationRecordsCount;
    private Integer certificationsCount;
    private Integer projectsCount;
    private Integer languagesCount;
    private String skillsStatus;
    private Integer canonicalSkillsCount;
    private Integer ambiguousSkillsCount;
    private Integer unrecognizedSkillsCount;
    private String downloadUri;
    private String previewUri;
}

