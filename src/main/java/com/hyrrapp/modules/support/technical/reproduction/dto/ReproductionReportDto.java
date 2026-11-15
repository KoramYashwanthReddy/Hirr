package com.hyrrapp.modules.support.technical.reproduction.dto;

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
public class ReproductionReportDto {
    private String reportId;
    private String caseId;
    private String title;
    private String problemSummary;
    private String preconditions;
    private String reproductionOutcome;
    private String frequency;
    private String severity;
    private String environment;
    private String appVersion;
    private String suspectedComponent;
    private String reporterId;
    private String reporterName;
    private String assignedInvestigatorId;
    private String assignedInvestigatorName;
    private String verificationNotes;
    private String status;
    private Integer attemptCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long version;

    @Builder.Default
    private List<ReproductionStepDto> steps = new ArrayList<>();

    @Builder.Default
    private List<ReproductionAttemptDto> attempts = new ArrayList<>();

    @Builder.Default
    private List<EvidenceDetailDto> evidenceList = new ArrayList<>();
}

