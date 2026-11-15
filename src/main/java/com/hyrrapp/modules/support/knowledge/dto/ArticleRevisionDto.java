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
public class ArticleRevisionDto {
    private String revisionId;
    private String articleId;
    private int revisionNumber;
    private String title;
    private String summary;
    private String content;
    private String articleType;
    private String visibilityScope;
    private String categoryId;
    private String tagsCsv;
    private String languageCode;
    private String authorId;
    private String authorName;
    private String changeSummary;
    private Integer restoredFromRevision;
    private LocalDateTime createdAt;
}
