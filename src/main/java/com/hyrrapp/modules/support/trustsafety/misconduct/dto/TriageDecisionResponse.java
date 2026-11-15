package com.hyrrapp.modules.support.trustsafety.misconduct.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TriageDecisionResponse {

    private Long id;
    private Long reportId;
    private String reportReference;
    private String decision;
    private String decisionReason;
    private String decidedById;
    private String decidedByName;
    private String previousStatus;
    private String newStatus;
    private String previousPriority;
    private String newPriority;
    private LocalDateTime createdAt;
}

