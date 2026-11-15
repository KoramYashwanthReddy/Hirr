package com.hyrrapp.modules.support.knowledge.quality.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ArticleFeedbackDto {
    private String feedbackId;
    private String articleId;
    private String articleTitle;
    private int revisionNumber;
    private Long userId;
    private String userEmail;
    private String userRole;
    private String companyId;
    private boolean isHelpful;
    private String feedbackCategory;
    private String commentText;
    private String reviewStatus;
    private String reviewedBy;
    private LocalDateTime reviewedAt;
    private String moderationNotes;
    private LocalDateTime createdAt;
}

