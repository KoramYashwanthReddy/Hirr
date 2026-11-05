package com.hyrrapp.search.dynamicfilter;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.search.document.SearchEntityType;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Preview DTO for validating dynamic filter expressions (Module 65).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DynamicFilterPreviewDto {

    private boolean valid;
    private SearchEntityType domain;
    private String humanReadableFilterExpression;
    private String compiledBooleanFilter;
    private boolean astValid;
    private int ruleCount;
    private int depth;

    @Builder.Default
    private List<String> validationMessages = new ArrayList<>();
}

