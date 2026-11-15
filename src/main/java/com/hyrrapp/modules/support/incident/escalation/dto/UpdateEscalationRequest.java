package com.hyrrapp.modules.support.incident.escalation.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateEscalationRequest {

    private String category;

    private String categoryDetails;

    private String reason;

    private Long incidentId;

    private String incidentReference;

    private String assignedManagerId;

    private String assignedManagerName;

    private LocalDateTime targetAcknowledgementAt;

    private LocalDateTime targetResponseAt;

    private LocalDateTime targetResolutionAt;
}

