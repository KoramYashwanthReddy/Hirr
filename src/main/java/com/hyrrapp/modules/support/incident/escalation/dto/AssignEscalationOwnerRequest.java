package com.hyrrapp.modules.support.incident.escalation.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssignEscalationOwnerRequest {

    @NotBlank(message = "Owner ID is required")
    private String ownerId;

    @NotBlank(message = "Owner name is required")
    private String ownerName;

    private String ownerEmail;

    @NotBlank(message = "Assignment reason is required")
    private String reason;

    private String pendingTasks;
}

