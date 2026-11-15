package com.hyrrapp.modules.support.technical.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DiagnosticCaseActivityDto {

    private Long id;
    private String activityId;
    private String caseId;
    private String activityType;
    private String actorId;
    private String actorName;
    private String actorRole;
    private String previousValue;
    private String newValue;
    private String details;
    private LocalDateTime createdAt;
}

