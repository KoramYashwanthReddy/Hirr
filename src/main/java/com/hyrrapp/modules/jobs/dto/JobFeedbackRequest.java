package com.hyrrapp.modules.jobs.dto;

import com.hyrrapp.modules.jobs.entity.JobFeedbackCategory;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobFeedbackRequest {

    @NotNull(message = "Feedback category is required")
    private JobFeedbackCategory category;

    @Size(max = 2000, message = "Feedback message must not exceed 2000 characters")
    private String message;
}
