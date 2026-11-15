package com.hyrrapp.modules.support.improvement.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImprovementAuditEventDto {
    private String eventId;
    private String entityType;
    private String entityId;
    private String action;
    private Long actorId;
    private String actorName;
    private String summary;
    private LocalDateTime createdAt;
}

