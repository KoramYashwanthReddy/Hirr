package com.hyrrapp.modules.support.knowledge.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KnowledgeBaseOverviewDto {
    private long totalArticles;
    private long draftArticles;
    private long publishedArticles;
    private long unpublishedArticles;
    private long archivedArticles;
    private long totalViews;
    private Map<String, Long> articlesByType;
    private Map<String, Long> articlesByVisibility;
}

