package com.hyrrapp.common.contract.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompatibilityAnalysisResultDto {
    private String status; // COMPATIBLE, BREAKING_CHANGE, REVIEW_REQUIRED, INSUFFICIENT_EVIDENCE
    private String summary;
    private List<String> breakingChanges;
    private List<String> compatibleChanges;
    private List<String> reviewRequiredNotes;
    private String baseHash;
    private String candidateHash;
    private Boolean isAllowedInCiCd;
}

