package com.hyrrapp.modules.application.transparency.dto;

import com.hyrrapp.modules.application.transparency.enums.CandidateTimelineEventType;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CandidateTimelineEventDto {

    private String eventId;
    private LocalDateTime timestamp;
    private CandidateTimelineEventType eventType;
    private String title;
    private String description;
    private String badgeType; // primary, success, warning, neutral, danger
}

