package com.hyrrapp.search.querybuilder;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConditionGroupDto implements Serializable {
    @Builder.Default
    private LogicalCombinator combinator = LogicalCombinator.AND;

    @Builder.Default
    private List<ConditionRuleDto> conditions = new ArrayList<>();

    @Builder.Default
    private List<ConditionGroupDto> groups = new ArrayList<>();

    private boolean negated;
}

