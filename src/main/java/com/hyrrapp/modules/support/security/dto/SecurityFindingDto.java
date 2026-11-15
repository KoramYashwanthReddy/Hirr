package com.hyrrapp.modules.support.security.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SecurityFindingDto {

    private String findingId;
    private String title;
    private String cweCode;
    private String severity; // CRITICAL, HIGH, MEDIUM, LOW, INFO
    private String status;   // CONFIRMED, REMEDIATED, VERIFIED, FALSE_POSITIVE
    private String affectedComponent;
    private String remediationDetails;
    private String testReference;
    private Instant detectedAt;
    private Instant verifiedAt;
    private String verifiedBy;
}

