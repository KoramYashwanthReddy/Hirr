package com.hyrrapp.modules.support.knowledge.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ArticleApprovalRequestDto {
    private String requestId;
    private String articleId;
    private String articleTitle;
    private String revisionId;
    private int revisionNumber;
    private String requestingUserId;
    private String requestingUserName;
    private String workflowState;
    private String assignedReviewerId;
    private String assignedReviewerName;
    private LocalDateTime decisionTimestamp;
    private String decisionMakerId;
    private String decisionMakerName;
    private String rejectionReason;
    private String reviewComments;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
