package com.hyrrapp.modules.resumeintelligence.quality.dto;

import com.hyrrapp.modules.resumeintelligence.quality.enums.AssessmentStatus;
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
public class ResumeQualityAssessmentProfileDto {
    private Long resumeVersionId;
    private Long documentId;
    private Long candidateId;
    private int overallScore;
    private AssessmentStatus status;
    private String statusDisplayName;
    private String ruleSetVersion;

    @Builder.Default
    private List<CategoryAssessmentResultDto> categoryResults = new ArrayList<>();

    @Builder.Default
    private List<QualityIssueDto> issues = new ArrayList<>();

    @Builder.Default
    private List<String> recommendations = new ArrayList<>();

    private int passedRulesCount;
    private int failedRulesCount;
    private int skippedRulesCount;
    private int totalIssuesCount;

    private int criticalIssuesCount;
    private int errorIssuesCount;
    private int warningIssuesCount;
    private int infoIssuesCount;

    @Builder.Default
    private List<String> dataLimitations = new ArrayList<>();

    private LocalDateTime calculatedAt;
    private long durationMs;
}

