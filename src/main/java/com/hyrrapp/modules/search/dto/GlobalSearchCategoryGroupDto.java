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
public class GlobalSearchCategoryGroupDto {
    private String category;
    private String label;
    private int count;
    private List<GlobalSearchResultDto> items;
}
