package com.hyrrapp.modules.support.incident.escalation.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EscalationDeadlineResponse {

    private Long id;
    private Long escalationId;
    private String deadlineType;
    private LocalDateTime targetDeadlineAt;
    private LocalDateTime actualCompletedAt;
    private String status;
    private Long breachMinutes;
    private String statusChangeReason;
    private LocalDateTime lastEvaluatedAt;
    private LocalDateTime createdAt;
}

