package com.hyrrapp.search.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.search.navigation.FacetGroupDto;
import lombok.*;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CategoryResultDto {
    private long total;
    private int page;
    private int size;
    private Integer totalPages;
    private Boolean hasMore;
    private Boolean countExact;
    private List<?> items;
    private Map<String, FacetGroupDto> facets;
}
