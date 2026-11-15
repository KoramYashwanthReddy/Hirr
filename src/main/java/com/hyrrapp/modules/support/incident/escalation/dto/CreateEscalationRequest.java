package com.hyrrapp.modules.support.incident.escalation.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateEscalationRequest {

    @NotBlank(message = "Case ID is required")
    private String caseId;

    @NotBlank(message = "Case reference is required")
    private String caseReference;

    private String caseTitle;

    private Long incidentId;

    private String incidentReference;

    private Long companyId;

    private String companyName;

    @NotBlank(message = "Escalation category is required")
    private String category;

    private String categoryDetails;

    @NotBlank(message = "Escalation reason is required")
    private String reason;

    @Builder.Default
    private String priority = "P2_HIGH";

    private String assignedManagerId;

    private String assignedManagerName;

    private LocalDateTime targetAcknowledgementAt;

    private LocalDateTime targetResponseAt;

    private LocalDateTime targetResolutionAt;
}

