package com.hyrrapp.modules.support.knowledge.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HelpCenterLandingDto {
    private String userRole;
    private String roleFamily;
    private List<KnowledgeCategoryDto> categories;
    private List<KnowledgeArticleDto> recommendedArticles;
    private List<String> featuredTopics;
    private List<String> supportedContexts;
    private long totalAccessibleArticles;
}

