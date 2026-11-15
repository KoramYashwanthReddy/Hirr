package com.hyrrapp.modules.support.trustsafety.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InvestigationAuditDto {

    private Long id;
    private Long investigationId;
    private String investigationReference;
    private String eventType;
    private String actorId;
    private String actorName;
    private String actionSummary;
    private String fromStatus;
    private String toStatus;
    private String metadataJson;
    private LocalDateTime createdAt;
}

