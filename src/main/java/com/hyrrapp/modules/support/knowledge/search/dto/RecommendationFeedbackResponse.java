package com.hyrrapp.modules.support.knowledge.search.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecommendationFeedbackResponse {
    private String feedbackId;
    private String articleId;
    private String contextType;
    private String feedbackType;
    private String status;
    private LocalDateTime createdAt;
}

