package com.hyrrapp.modules.candidate.interviewprep.dto;

import com.hyrrapp.modules.candidate.interviewprep.entity.PrepPlanStatus;
import com.hyrrapp.modules.candidate.planner.entity.ApplicationPriorityLevel;
import lombok.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PrepPlanDto {
    private Long id;
    private Long applicationId;
    private String jobTitle;
    private String companyName;
    private String applicationStatus;
    private Long interviewId;
    private String interviewRound;
    private Instant interviewScheduledAt;
    private String interviewStatus;
    private String title;
    private String description;
    private ApplicationPriorityLevel priority;
    private PrepPlanStatus status;
    private Instant targetCompletionDate;
    private Instant completedAt;
    private String templateApplied;
    private int totalChecklistItems;
    private int completedChecklistItems;
    private int completionPercentage;
    @Builder.Default
    private List<PrepChecklistItemDto> checklistItems = new ArrayList<>();
    private Instant createdAt;
    private Instant updatedAt;
}

