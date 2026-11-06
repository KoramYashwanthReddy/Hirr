package com.hyrrapp.modules.resumeintelligence.comparison.dto;

import com.hyrrapp.modules.resumeintelligence.versioning.dto.ResumeVersionDto;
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
public class ResumeVersionComparisonResultDto {

    private Long documentId;
    private Long rootDocumentId;
    private Long candidateId;

    private ResumeVersionDto baselineVersion;
    private ResumeVersionDto comparisonVersion;

    private LocalDateTime comparedAt;
    private String comparisonDirection; // e.g. "v1 -> v2 (Chronological)"

    private ComparisonSummaryDto summary;

    @Builder.Default
    private List<FieldChangeDto> personalInfoChanges = new ArrayList<>();

    @Builder.Default
    private List<SkillChangeDto> skillChanges = new ArrayList<>();

    @Builder.Default
    private List<EmploymentChangeDto> employmentChanges = new ArrayList<>();

    @Builder.Default
    private List<EducationChangeDto> educationChanges = new ArrayList<>();

    @Builder.Default
    private List<CertificationChangeDto> certificationChanges = new ArrayList<>();

    @Builder.Default
    private List<ProjectChangeDto> projectChanges = new ArrayList<>();

    @Builder.Default
    private List<LanguageChangeDto> languageChanges = new ArrayList<>();

    private QualityAssessmentComparisonDto qualityComparison;
    private DocumentDiagnosticsComparisonDto diagnosticsComparison;

    @Builder.Default
    private List<String> warnings = new ArrayList<>();
}

