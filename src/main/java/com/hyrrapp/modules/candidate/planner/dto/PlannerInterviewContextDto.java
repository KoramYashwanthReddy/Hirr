package com.hyrrapp.modules.candidate.planner.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlannerInterviewContextDto {
    private Long interviewId;
    private Long applicationId;
    private String companyName;
    private String jobTitle;
    private String round;
    private String interviewType;
    private LocalDateTime scheduledAt;
    private Integer durationMinutes;
    private String timezone;
    private String meetingLink;
    private String status;
    private long preparationTasksCount;
}

