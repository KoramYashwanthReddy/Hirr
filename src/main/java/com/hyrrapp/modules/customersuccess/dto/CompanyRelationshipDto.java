package com.hyrrapp.modules.customersuccess.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyRelationshipDto {
    private String relationshipId;
    private Long companyId;
    private String companyName;
    private String relationshipStatus; // ACTIVE, AT_RISK, DORMANT, OFFBOARDED
    private String segment; // ENTERPRISE, MID_MARKET, SMB, STARTUP
    private String tier;
    private String priority; // LOW, NORMAL, HIGH, CRITICAL
    private String healthStatus; // HEALTHY, NEEDS_ATTENTION, AT_RISK, CRITICAL, UNKNOWN
    private Long assignedOwnerId;
    private String assignedOwnerName;
    private String assignedOwnerEmail;
    private LocalDateTime relationshipStartDate;
    private LocalDateTime lastInteractionAt;
    private LocalDateTime nextFollowUpAt;
    private String relationshipSummary;
    private String currentObjectivesSummary;
    private String relationshipRisksSummary;
    private String internalOperationalNotes;
    private Long createdByUserId;
    private Long updatedByUserId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

