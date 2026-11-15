package com.hyrrapp.modules.support.incident.escalation.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransferEscalationOwnerRequest {

    @NotBlank(message = "New owner ID is required")
    private String newOwnerId;

    @NotBlank(message = "New owner name is required")
    private String newOwnerName;

    private String newOwnerEmail;

    @NotBlank(message = "Transfer reason is required")
    private String transferReason;

    private String handoffSummary;

    private String pendingTasks;
}

