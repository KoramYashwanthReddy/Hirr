package com.hyrrapp.modules.support.trustsafety.recruitment.dto;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobInvestigationContextDto {

    private Long jobId;
    private String title;
    private String subtitle;
    private String company;
    private Long companyId;
    private String companyDomain;
    private String location;
    private String workMode;
    private String status;
    private String description;
    private String compensationText;
    private Long assignedRecruiterId;
    private String recruiterName;
    private List<RecruitmentAllegationResponse> allegations;
    private List<RiskIndicatorResponse> riskIndicators;
    private List<RecruitmentInvestigationResponse> relatedJobInvestigations;
}

