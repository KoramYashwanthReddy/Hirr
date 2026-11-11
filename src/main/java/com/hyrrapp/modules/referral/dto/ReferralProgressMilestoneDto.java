package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Safe, user-visible recruitment lifecycle milestone (Module 75 Section 5.1 & 6.3).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralProgressMilestoneDto {

    private String milestoneKey;
    private String title;
    private String description;
    private String status; // COMPLETED, CURRENT, UPCOMING, INELIGIBLE
    private LocalDateTime occurredAt;
    private int stepNumber;
}

