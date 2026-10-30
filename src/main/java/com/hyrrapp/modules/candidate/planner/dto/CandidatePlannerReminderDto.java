package com.hyrrapp.modules.candidate.planner.dto;

import com.hyrrapp.modules.candidate.planner.entity.ReminderStatus;
import com.hyrrapp.modules.candidate.planner.entity.ReminderType;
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
public class CandidatePlannerReminderDto {
    private Long id;
    private Long taskId;
    private String taskTitle;
    private LocalDateTime remindAt;
    private ReminderType reminderType;
    private ReminderStatus status;
    private LocalDateTime sentAt;
    private LocalDateTime createdAt;
}

