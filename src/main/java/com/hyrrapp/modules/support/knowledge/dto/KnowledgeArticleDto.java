package com.hyrrapp.modules.support.knowledge.dto;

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
public class KnowledgeArticleDto {
    private String articleId;
    private String slug;
    private String title;
    private String summary;
    private String content;
    private String articleType;
    private String lifecycleState;
    private String visibilityScope;
    private String scopeType;
    private String scopeId;
    private String primaryCategory;
    private List<String> tags;
    private String languageCode;
    private int estimatedReadTimeMinutes;
    private int viewCount;
    private String authorId;
    private String authorName;
    private String lastModifiedBy;
    private String publishedBy;
    private LocalDateTime publishedAt;
    private LocalDateTime archivedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long version;
}

