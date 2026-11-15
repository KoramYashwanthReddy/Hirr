package com.hyrrapp.modules.jobs.postlaunch.dto;

import com.hyrrapp.modules.jobs.postlaunch.enums.FeedbackCategory;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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
public class CandidateFeedbackRequest {

    @NotNull(message = "Category is required")
    private FeedbackCategory category;

    @NotNull(message = "Rating (1-5) is required")
    @Min(value = 1, message = "Rating must be at least 1")
    @Max(value = 5, message = "Rating cannot exceed 5")
    private Integer rating;

    @NotNull(message = "Workflow stage is required")
    @Size(max = 50, message = "Workflow stage name cannot exceed 50 characters")
    private String workflowStage;

    private Long jobId;

    @Size(max = 1000, message = "Feedback comment cannot exceed 1000 characters")
    private String feedbackText;

    @Size(max = 100, message = "Issue reference cannot exceed 100 characters")
    private String issueRef;
}

