package com.hyrrapp.search.dynamicfilter;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.search.querybuilder.QueryBuilderOperator;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Atomic rule condition within a dynamic filter group (Module 65).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DynamicFilterRuleDto {

    private String field;
    private QueryBuilderOperator operator;

    @Builder.Default
    private List<String> values = new ArrayList<>();

    private String secondaryValue;
    private boolean negated;

    public String getPrimaryValue() {
        return (values != null && !values.isEmpty()) ? values.get(0) : null;
    }
}

