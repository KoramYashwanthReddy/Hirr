package com.hyrrapp.modules.recruitment.consistency.dto;

import com.hyrrapp.modules.recruitment.consistency.enums.CompensationEligibility;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Result of evaluating or executing an authorized compensating action (Module 31).
 */
@Data
@Builder
public class CompensationResultDto {
    private boolean eligible;
    private CompensationEligibility eligibilityStatus;
    private String entityType;
    private Long entityId;
    private String actionTaken;
    private String previousStatus;
    private String newStatus;
    private String reason;
    private String operator;
    private String message;
    private LocalDateTime timestamp;
}

