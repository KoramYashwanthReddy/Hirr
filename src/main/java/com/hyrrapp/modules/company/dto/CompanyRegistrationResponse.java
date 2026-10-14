package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.RiskLevel;
import com.hyrrapp.modules.company.entity.VerificationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyRegistrationResponse {
    private Long companyId;
    private String companyName;
    private String domain;
    private String status;
    private VerificationStatus verificationStatus;
    private boolean emailVerified;
    private boolean domainMatched;
    private RiskLevel riskLevel;
    private Integer riskScore;
    private String ownerEmail;
    private Long caseId;
    private String caseNumber;
    private String token;
    private String message;
    private Integer uploadedDocumentsCount;
}
