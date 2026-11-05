package com.hyrrapp.search.dynamicfilter;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.search.querybuilder.LogicalCombinator;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Composite group node of dynamic filter conditions (Module 65).
 * Supports recursive nesting, AND/OR logical combinators, and group-level negation (NOT).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DynamicFilterGroupDto {

    @Builder.Default
    private LogicalCombinator combinator = LogicalCombinator.AND;

    private boolean negated;

    @Builder.Default
    private List<DynamicFilterRuleDto> rules = new ArrayList<>();

    @Builder.Default
    private List<DynamicFilterGroupDto> groups = new ArrayList<>();
}

