package com.hyrrapp.modules.support.trustsafety.recruitment.dto;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanyInvestigationContextDto {

    private Long companyId;
    private String name;
    private String domain;
    private String website;
    private String industry;
    private String status;
    private String verificationStatus;
    private String description;
    private String contactPersonName;
    private String contactEmail;
    private List<JobSummaryDto> activeJobPostings;
    private List<RecruitmentAllegationResponse> companyAllegations;
    private List<RiskIndicatorResponse> companyRiskIndicators;
    private List<RecruitmentInvestigationResponse> relatedCompanyInvestigations;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class JobSummaryDto {
        private Long id;
        private String title;
        private String status;
        private String location;
    }
}

