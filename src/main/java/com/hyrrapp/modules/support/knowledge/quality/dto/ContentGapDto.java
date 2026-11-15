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
public class ContentGapDto {
    private String gapId;
    private String groupingKey;
    private String gapCategory;
    private String topicTitle;
    private String contextId;
    private String issueType;
    private String relatedArticleId;
    private String relatedFlowId;
    private String evidenceSummary;
    private int occurrenceCount;
    private String priority;
    private String status;
    private String assignedOwner;
    private LocalDateTime firstObservedAt;
    private LocalDateTime lastObservedAt;
    private LocalDateTime resolvedAt;
}

