package com.hyrrapp.modules.billing.risk.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RiskCaseEventDto {

    private Long id;
    private String caseId;
    private String eventType;
    private String actorEmail;
    private String actorRole;
    private String previousStatus;
    private String newStatus;
    private String notes;
    private LocalDateTime createdAt;
}
