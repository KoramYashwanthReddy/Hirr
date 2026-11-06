package com.hyrrapp.modules.resumeintelligence.qualifications.model;

import com.hyrrapp.modules.resumeintelligence.qualifications.enums.QualificationsExtractionStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Aggregate qualification profile holding education, certification, project, and language extractions.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExtractedQualificationsProfile {

    private Long resumeVersionId;
    private Long documentId;
    private Long candidateId;

    private QualificationsExtractionStatus status;
    private String statusDisplay;

    @Builder.Default
    private List<ExtractedEducationRecord> educationRecords = new ArrayList<>();

    @Builder.Default
    private List<ExtractedCertificationRecord> certifications = new ArrayList<>();

    @Builder.Default
    private List<ExtractedProjectRecord> projects = new ArrayList<>();

    @Builder.Default
    private List<ExtractedLanguageRecord> languages = new ArrayList<>();

    private int educationCount;
    private int certificationsCount;
    private int projectsCount;
    private int languagesCount;

    @Builder.Default
    private List<String> warnings = new ArrayList<>();

    private long durationMs;
    private Instant extractedAt;
}

