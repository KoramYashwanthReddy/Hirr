package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.DuplicateCheckStatus;
import com.hyrrapp.modules.company.entity.RiskLevel;
import com.hyrrapp.modules.company.entity.VerificationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyVerificationResponse {
    private Long id;
    private Long companyId;
    private String companyName;
    private String legalName;
    private String domain;
    private String website;
    private String ownerName;
    private String ownerEmail;
    private String ownerPhone;
    private VerificationStatus status;
    private RiskLevel riskLevel;
    private Integer riskScore;
    private boolean emailVerified;
    private boolean domainMatched;
    private boolean websiteVerified;
    private DuplicateCheckStatus duplicateCheckStatus;
    private List<String> riskReasons;
    private String additionalInfoRequested;
    private String rejectionReason;
    private String reviewedByEmail;
    private LocalDateTime reviewedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
