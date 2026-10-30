package com.hyrrapp.modules.candidate.planner.dto;

import com.hyrrapp.modules.candidate.planner.entity.ReminderType;
import jakarta.validation.constraints.NotNull;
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
public class CreatePlannerReminderRequest {

    @NotNull(message = "Reminder type is required")
    private ReminderType reminderType;

    private LocalDateTime customRemindAt;
}

