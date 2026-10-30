package com.hyrrapp.modules.recruitment.consistency.dto;

import com.hyrrapp.modules.recruitment.consistency.enums.ReconciliationStatus;
import com.hyrrapp.modules.recruitment.consistency.enums.ReconciliationType;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Representation of an individual reconciliation finding or discrepancy (Module 31).
 */
@Data
@Builder
public class ReconciliationDiscrepancyDto {
    private Long id;
    private ReconciliationType reconciliationType;
    private String entityType;
    private Long entityId;
    private Long companyId;
    private ReconciliationStatus status;
    private String discrepancyDetails;
    private String actionTaken;
    private String operator;
    private LocalDateTime reconciledAt;
}

