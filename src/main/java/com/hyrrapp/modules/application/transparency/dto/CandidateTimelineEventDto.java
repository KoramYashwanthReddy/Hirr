package com.hyrrapp.modules.application.transparency.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.application.transparency.enums.CandidateTimelineEventType;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Module 39: Authoritative candidate-facing timeline event DTO.
 * Represents genuine lifecycle events (submission, status transitions, commitments, interviews, offers)
 * with strict exclusion of internal recruiter activity.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CandidateTimelineEventDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private String eventId;
    private Long applicationId;
    private LocalDateTime timestamp;
    private CandidateTimelineEventType eventType;
    private String title;
    private String description;
    private String badgeType; // primary, success, warning, neutral, danger, info
    private String previousStatus;
    private String newStatus;
    private String actorRole; // CANDIDATE, RECRUITER, HIRING_MANAGER, SYSTEM
    private Boolean isCurrentState;
    private String deduplicationKey;
}
