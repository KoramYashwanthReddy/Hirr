package com.hyrrapp.modules.candidate.interviewprep.dto;

import com.hyrrapp.modules.candidate.interviewprep.entity.PrepPlanStatus;
import com.hyrrapp.modules.candidate.planner.entity.ApplicationPriorityLevel;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdatePrepPlanRequest {

    @Size(max = 255, message = "Title must not exceed 255 characters")
    private String title;

    @Size(max = 4000, message = "Description must not exceed 4000 characters")
    private String description;

    private ApplicationPriorityLevel priority;

    private PrepPlanStatus status;

    private Instant targetCompletionDate;
}

