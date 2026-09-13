package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyApplicationSubtabDto {
    private Long id;
    private String candidateName;
    private String candidateEmail;
    private String candidatePhone;
    private String appliedJobTitle;
    private String stageStatus;
    private String stageClass;
    private String appliedDate;
    private String matchPercentage;
    private String experience;
    private String resumeFileName;
}
