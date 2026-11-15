package com.hyrrapp.modules.jobs.postlaunch.dto;

import com.hyrrapp.modules.jobs.postlaunch.enums.FeedbackCategory;
import com.hyrrapp.modules.jobs.postlaunch.enums.FeedbackReviewStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateFeedbackDto {

    private Long id;
    private Long userId;
    private FeedbackCategory category;
    private Integer rating;
    private String workflowStage;
    private Long jobId;
    private String feedbackText;
    private String issueRef;
    private FeedbackReviewStatus reviewStatus;
    private String reviewNotes;
    private String reviewedBy;
    private LocalDateTime reviewedAt;
    private LocalDateTime createdAt;
}

