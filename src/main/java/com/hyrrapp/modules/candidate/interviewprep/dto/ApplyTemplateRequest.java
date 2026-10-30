package com.hyrrapp.modules.candidate.interviewprep.dto;

import com.hyrrapp.modules.candidate.planner.entity.ApplicationPriorityLevel;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ApplyTemplateRequest {

    @NotNull(message = "Template ID is required")
    private Long templateId;

    @Size(max = 255, message = "Plan title must not exceed 255 characters")
    private String customTitle;

    private Long applicationId;

    private Long interviewId;

    @Builder.Default
    private ApplicationPriorityLevel priority = ApplicationPriorityLevel.NORMAL;

    private Instant targetCompletionDate;
}

