package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyAccessPolicyDto {

    private Long companyId;
    private String companyName;
    private String verificationStatus;
    private String operationalStatus;
    private String memberRole;
    private boolean recruitmentAccessGranted;
    private boolean portalAccessGranted;
    private boolean profileEditGranted;
    private boolean evidenceUploadGranted;
    private Map<String, Boolean> features;
    private Map<String, String> featureStatus;
    private List<String> restrictions;
    private List<String> eligibleFeatures;
    private List<String> lockedFeatures;
    private Long activeCaseId;
    private String caseNumber;
    private String currentStage;
    private String nextRequiredAction;
    private List<String> permittedActions;
    private Map<String, String> restrictedCapabilities;
    private LocalDateTime policyEvaluationTimestamp;
    private String policyVersion;
    private String summaryMessage;
    private String statusDescription;
}
