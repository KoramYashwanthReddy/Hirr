package com.hyrrapp.modules.support.sla.compliance.investigation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvestigationHistoryDto {

    private String id;
    private String investigationId;
    private String actionType;
    private InvestigationStatus fromStatus;
    private InvestigationStatus toStatus;
    private Long actorId;
    private String actorName;
    private String actorRole;
    private String notes;
    private Instant recordedAt;
}

