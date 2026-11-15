package com.hyrrapp.modules.support.incident.escalation.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateExecutiveComplaintRequest {

    private String caseId;

    private String caseReference;

    private Long escalationId;

    private String escalationReference;

    private Long companyId;

    private String companyName;

    private String customerContactName;

    private String customerContactEmail;

    private String customerContactTitle;

    @Builder.Default
    private String category = "SERVICE_QUALITY";

    private String categoryDetails;

    @Builder.Default
    private String intakeSource = "EXECUTIVE_OUTREACH";

    private LocalDateTime dateReceived;

    @NotBlank(message = "Subject is required")
    private String subject;

    @NotBlank(message = "Summary is required")
    private String summary;

    @NotBlank(message = "Detailed description is required")
    private String detailedDescription;

    private String requestedOutcome;

    @Builder.Default
    private String confidentialityLevel = "RESTRICTED";

    private String assignedManagerId;

    private String assignedManagerName;

    private String assignedManagerEmail;
}

