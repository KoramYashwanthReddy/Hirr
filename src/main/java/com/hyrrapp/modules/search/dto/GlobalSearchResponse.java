package com.hyrrapp.modules.search.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GlobalSearchResponse {
    private String query;
    private int totalResults;
    private List<GlobalSearchCategoryGroupDto> categoryGroups;
    private List<GlobalSearchResultDto> topResults;
}
