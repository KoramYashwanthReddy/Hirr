package com.hyrrapp.common.closure.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DefectItemDto {
    private String defectId;
    private String severity; // CRITICAL, HIGH, MEDIUM, LOW
    private String affectedModules;
    private String description;
    private String rootCause;
    private String businessImpact;
    private String remediation;
    private String verificationStatus; // RESOLVED_AND_VERIFIED, MITIGATED, OPEN
    private Boolean releaseBlocking;
}

