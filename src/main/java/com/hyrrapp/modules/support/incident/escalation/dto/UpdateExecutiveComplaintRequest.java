package com.hyrrapp.modules.support.incident.escalation.dto;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateExecutiveComplaintRequest {

    private String subject;

    private String summary;

    private String detailedDescription;

    private String requestedOutcome;

    private String confidentialityLevel;

    private String status;

    private String assignedManagerId;

    private String assignedManagerName;

    private String assignedManagerEmail;
}

