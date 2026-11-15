package com.hyrrapp.modules.support.experience.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerExperienceAuditEventDto {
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

