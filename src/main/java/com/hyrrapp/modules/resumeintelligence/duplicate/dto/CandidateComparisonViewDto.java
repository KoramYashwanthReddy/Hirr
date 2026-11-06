package com.hyrrapp.modules.resumeintelligence.duplicate.dto;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CandidateComparisonViewDto {

    private CandidateRecordSummaryDto sourceCandidate;
    private CandidateRecordSummaryDto targetCandidate;
    private List<FieldComparisonDto> fieldComparisons;
    private List<String> sharedSkills;
    private List<String> conflictingFields;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CandidateRecordSummaryDto {
        private Long candidateId;
        private String fullName;
        private String email;
        private String phone;
        private String location;
        private String headline;
        private int documentCount;
        private int applicationCount;
        private int interviewCount;
        private int skillCount;
        private int experienceCount;
        private int educationCount;
        private boolean active;
        private String registeredDate;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class FieldComparisonDto {
        private String fieldName;
        private String sourceValue;
        private String targetValue;
        private boolean match;
    }
}

