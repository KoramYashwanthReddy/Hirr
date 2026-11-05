package com.hyrrapp.search.querybuilder;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConditionRuleDto implements Serializable {
    private String field;
    private QueryBuilderOperator operator;
    private Object value;
    private Object secondaryValue;
    private boolean negated;
}

