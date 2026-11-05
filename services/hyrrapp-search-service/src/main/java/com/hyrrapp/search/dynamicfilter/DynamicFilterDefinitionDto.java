package com.hyrrapp.search.dynamicfilter;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.querybuilder.QueryBuilderOperator;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Metadata descriptor for a dynamically filterable search attribute (Module 65).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DynamicFilterDefinitionDto {

    private String field;
    private String displayName;
    private SearchEntityType domain;
    private FilterValueType valueType;

    @Builder.Default
    private List<QueryBuilderOperator> supportedOperators = new ArrayList<>();

    @Builder.Default
    private List<String> allowedValues = new ArrayList<>();

    private boolean multiSelect;
    private boolean rangeSupported;
    private String defaultValue;
    private String dependsOnField;
    private boolean requiresRecruiterOrAdmin;
    private String openSearchFieldPath;
}

