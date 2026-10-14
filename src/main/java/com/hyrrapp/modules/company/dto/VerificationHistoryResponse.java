package com.hyrrapp.modules.company.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerificationHistoryResponse {

    private Long id;
    private String action;
    private String stageKey;
    private String stageName;
    private String actorEmail;
    private String actorType;
    private String previousStatus;
    private String newStatus;
    private String reason;
    private String details;
    private String correlationId;
    private LocalDateTime createdAt;
}
