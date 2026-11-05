package com.hyrrapp.notification.feedback;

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
public class SubmitFeedbackRequest {

    @NotNull(message = "feedbackType is required")
    private FeedbackType feedbackType;

    @Size(max = 500, message = "Comment must not exceed 500 characters")
    private String comment;
}

