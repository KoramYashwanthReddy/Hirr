package com.hyrrapp.modules.support.knowledge.quality.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.HashMap;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ArticleFeedbackSummaryDto {
    private String articleId;
    private long totalFeedback;
    private long helpfulCount;
    private long notHelpfulCount;
    private double helpfulnessPercentage;

    @Builder.Default
    private Map<String, Long> categoryCounts = new HashMap<>();
}

