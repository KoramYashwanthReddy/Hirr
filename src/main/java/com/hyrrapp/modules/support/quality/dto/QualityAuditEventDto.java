package com.hyrrapp.modules.support.quality.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QualityAuditEventDto {
    private String eventId;
    private String entityType;
    private String entityId;
    private String action;
    private Long actorId;
    private String actorName;
    private String actorRole;
    private String detailsJson;
    private LocalDateTime createdAt;
}

