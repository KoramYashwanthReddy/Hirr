package com.hyrrapp.modules.resumeintelligence.duplicate.dto;

import com.hyrrapp.modules.resumeintelligence.duplicate.enums.ReconciliationStatus;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CandidateReconciliationResultDto {

    private boolean success;
    private ReconciliationStatus status;
    private Long canonicalCandidateId;
    private String canonicalCandidateName;
    private Long mergedCandidateId;
    private String mergedCandidateName;
    private int reconciledDocumentsCount;
    private int reconciledApplicationsCount;
    private int reconciledInterviewsCount;
    private int reconciledSkillsCount;
    private int reconciledExperiencesCount;
    private int reconciledEducationsCount;
    private List<String> actionsSummary;
    private String message;
    private LocalDateTime reconciledAt;
}

