package com.hyrrapp.modules.support.selfservice.portal.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SelfServiceSearchResponseDto {
    private String query;
    private String category;
    private String tag;
    private String audience;
    private int page;
    private int size;
    private long totalResults;
    private int totalPages;
    private boolean aiAssisted;
    private String rankingStrategy;
    private String emptyResultGuidance;
    private List<String> suggestedCategories;
    private List<SelfServiceArticleDetailDto> results;
}

