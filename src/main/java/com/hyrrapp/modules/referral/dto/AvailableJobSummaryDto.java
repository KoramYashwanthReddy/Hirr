package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AvailableJobSummaryDto {
    private Long jobId;
    private String title;
    private String department;
    private String location;
    private String status;
    private String employmentType;
    private Integer openingsCount;
    private LocalDateTime publishedAt;
    private LocalDateTime expiresAt;
    private boolean eligibleForReferral;
    private String ineligibilityReason;
    private boolean alreadyAssociated;
    private Long existingAssociationId;
}

