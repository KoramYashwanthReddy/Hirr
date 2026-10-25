package com.hyrrapp.modules.jobs.form.dto;

import com.hyrrapp.modules.jobs.form.enums.ConditionOperator;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Deterministic conditional visibility rule.
 * The field will only appear if the condition on parent field is satisfied.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FieldConditionalRule {
    /**
     * Field key of the parent field this rule depends on.
     */
    private String dependsOnFieldKey;

    /**
     * Operator used to evaluate condition.
     */
    private ConditionOperator operator;

    /**
     * Target expected value for scalar comparison.
     */
    private String expectedValue;

    /**
     * Target expected values for multi-value / IN comparisons.
     */
    private List<String> expectedValues;
}
