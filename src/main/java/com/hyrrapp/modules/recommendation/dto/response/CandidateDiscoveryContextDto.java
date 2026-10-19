package com.hyrrapp.modules.recommendation.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Recruiter discovery context DTO providing active company details and selectable job requisitions (Module 17).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateDiscoveryContextDto {

    private Long companyId;
    private String companyName;
    private String companyDomain;
    private String userRole;
    private Long activeJobCount;

    @Builder.Default
    private List<RequisitionSummaryDto> activeJobs = new ArrayList<>();

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RequisitionSummaryDto {
        private Long id;
        private String title;
        private String department;
        private String location;
        private String employmentType;
        private String experienceLevel;
        private String skills;
        private String status;
    }
}
