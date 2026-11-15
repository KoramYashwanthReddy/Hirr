package com.hyrrapp.modules.support.knowledge.quality.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewScheduleDto {
    private String scheduleId;
    private String articleId;
    private String articleTitle;
    private int reviewIntervalDays;
    private LocalDateTime lastReviewedAt;
    private String lastAuditId;
    private LocalDateTime nextReviewDueAt;
    private String responsibleTeam;
    private String reviewStatus;
    private boolean isOverdue;
}

