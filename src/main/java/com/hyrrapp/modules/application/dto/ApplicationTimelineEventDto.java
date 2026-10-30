package com.hyrrapp.modules.application.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApplicationTimelineEventDto {
    private String id;
    private String eventType; // SUBMISSION, STAGE_TRANSITION, RECRUITER_ASSIGNMENT, HIRING_MANAGER_ASSIGNMENT, COMMENT, TASK, INTERVIEW
    private LocalDateTime timestamp;
    private String actorName;
    private String actorRole;
    private String summary;
    private String detail;
    private Map<String, Object> metadata;
}

