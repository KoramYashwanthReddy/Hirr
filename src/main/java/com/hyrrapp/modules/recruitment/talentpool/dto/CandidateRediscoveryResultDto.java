package com.hyrrapp.modules.recruitment.talentpool.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateRediscoveryResultDto {

    private Long candidateUserId;
    private String fullName;
    private String headline;
    private String location;
    private List<String> skills;
    private Integer yearsOfExperience;
    private String currentCompany;
    private int pastApplicationsCount;
    private String lastAppliedJobTitle;
    private LocalDateTime lastAppliedDate;
    private String lastApplicationStatus;
    private boolean isEligibleForRediscovery;
    private boolean contactMasked;
    private boolean resumeMasked;
    private String email;
    private List<String> existingPoolNames;
}

