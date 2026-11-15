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
public class ArticleRevisionComparisonDto {
    private String articleId;
    private int sourceRevisionNumber;
    private int targetRevisionNumber;
    private boolean identical;
    private boolean titleChanged;
    private boolean summaryChanged;
    private boolean contentChanged;
    private boolean categoryChanged;
    private boolean visibilityChanged;
    private String oldTitle;
    private String newTitle;
    private String oldSummary;
    private String newSummary;
    private String oldCategory;
    private String newCategory;
    private String oldVisibility;
    private String newVisibility;
    private List<String> contentDiffLines;
}
