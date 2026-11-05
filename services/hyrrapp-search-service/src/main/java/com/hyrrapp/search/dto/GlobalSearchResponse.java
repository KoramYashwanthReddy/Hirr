package com.hyrrapp.search.dto;

import lombok.*;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GlobalSearchResponse {
    private String query;
    private Map<String, CategoryResultDto> categories;
    private long totalCount;
    private int page;
    private int size;
    private com.hyrrapp.search.naturallanguage.DeterministicQueryInterpretationDto interpretation;
}
