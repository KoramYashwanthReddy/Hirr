package com.hyrrapp.modules.customersuccess.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateCompanyRelationshipRequest {

    @NotNull(message = "companyId is required")
    private Long companyId;

    private String segment; // ENTERPRISE, MID_MARKET, SMB, STARTUP

    private String tier;

    private String priority; // LOW, NORMAL, HIGH, CRITICAL

    private Long assignedOwnerId;

    private String assignedOwnerName;

    private String assignedOwnerEmail;

    private String relationshipSummary;

    private String internalOperationalNotes;
}

