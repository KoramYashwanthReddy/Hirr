package com.hyrrapp.modules.support.automation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConditionNodeDto {

    /**
     * Logical combinator for group node: 'AND' or 'OR'.
     * Null if this node is a leaf condition.
     */
    private String operator;

    /**
     * Allowlisted field name for leaf condition, e.g. 'ticket.status', 'ticket.priority'.
     */
    private String field;

    /**
     * Comparison operator for leaf condition: EQUALS, NOT_EQUALS, IN, NOT_IN,
     * GREATER_THAN, GREATER_THAN_OR_EQUAL, LESS_THAN, LESS_THAN_OR_EQUAL,
     * IS_EMPTY, IS_NOT_EMPTY, CONTAINS, STARTS_WITH.
     */
    private String conditionOperator;

    /**
     * Target comparison value (string, number, boolean, or array for IN/NOT_IN).
     */
    private Object value;

    /**
     * Child nodes if this is a combinator group node.
     */
    private List<ConditionNodeDto> children;
}

