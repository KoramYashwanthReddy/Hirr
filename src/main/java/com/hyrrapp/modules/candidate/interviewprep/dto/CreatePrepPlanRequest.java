package com.hyrrapp.modules.candidate.interviewprep.dto;

import com.hyrrapp.modules.candidate.planner.entity.ApplicationPriorityLevel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.Instant;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreatePrepPlanRequest {

    @NotBlank(message = "Title is required")
    @Size(max = 255, message = "Title must not exceed 255 characters")
    private String title;

    @Size(max = 4000, message = "Description must not exceed 4000 characters")
    private String description;

    @Builder.Default
    private ApplicationPriorityLevel priority = ApplicationPriorityLevel.NORMAL;

    private Long applicationId;

    private Long interviewId;

    private Long templateId;

    private Instant targetCompletionDate;

    private List<CreateChecklistItemRequest> initialItems;
}

