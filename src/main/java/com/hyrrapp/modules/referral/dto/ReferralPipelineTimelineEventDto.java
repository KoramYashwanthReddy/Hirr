package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralPipelineTimelineEventDto {
    private String eventId;
    private String sourceType; // "REFERRAL" or "APPLICATION"
    private String eventType;
    private String title;
    private String description;
    private Long actorUserId;
    private String actorName;
    private String actorRole;
    private LocalDateTime occurredAt;
    private Map<String, Object> metadata;
}

