package com.hyrrapp.modules.support.audit.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VerificationSummaryDto {
    private String backendBuildStatus;
    private String backendTestStatus;
    private String frontendValidationStatus;
    private String databaseVerificationStatus;
    private String securityVerificationStatus;
    private String infrastructureStatus;
    private List<String> infrastructureBlockers;
    private List<String> unresolvedIssues;
}

