package com.hyrrapp.modules.resumeintelligence.candidate.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CandidateResumeIntelligenceDashboardDto {

    private int totalResumes;
    private int completedResumes;
    private int processingResumes;
    private int awaitingReviewResumes;
    private Long latestDocumentId;

    @Builder.Default
    private List<ResumeIntelligenceSummaryItemDto> resumes = new ArrayList<>();
}

