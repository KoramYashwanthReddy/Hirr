package com.hyrrapp.modules.jobs.postlaunch.dto;

import com.hyrrapp.modules.jobs.postlaunch.enums.FeedbackReviewStatus;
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
public class ReviewFeedbackRequest {

    @NotNull(message = "Review status is required")
    private FeedbackReviewStatus reviewStatus;

    @Size(max = 1000, message = "Review notes cannot exceed 1000 characters")
    private String reviewNotes;
}

