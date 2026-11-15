package com.hyrrapp.modules.support.knowledge.search.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchResultItemDto {
    private String articleId;
    private String slug;
    private String title;
    private String summary;
    private String primaryCategory;
    private List<String> tags;
    private Double relevanceScore;
    private String matchExplanation;
    private String articleType;
    private int estimatedReadTimeMinutes;
    private LocalDateTime publishedAt;
}

