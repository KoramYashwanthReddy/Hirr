package com.hyrrapp.modules.support.improvement.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CoachingSessionDto {
    private String sessionId;
    private String planId;
    private Long coachId;
    private Long agentId;
    private String sessionTitle;
    private String sessionType;
    private LocalDateTime scheduledStartTime;
    private LocalDateTime scheduledEndTime;
    private String timezone;
    private String status;
    private String agenda;
    private String privateNotes; // Filtered based on permissions
    private String agentVisibleNotes;
    private String agreedActions;
    private LocalDate followUpDate;
    private String cancellationReason;
    private String rescheduleReason;
    private String outcomeSummary;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

