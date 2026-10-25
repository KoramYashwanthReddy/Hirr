package com.hyrrapp.common.contract.form;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Conditional branching rule governing dynamic field visibility.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class FieldConditionalRule {
    private String triggerFieldKey;
    private String triggerValue;
    @Builder.Default
    private String action = "SHOW";
    @Builder.Default
    private ConditionOperator operator = ConditionOperator.EQUALS;
}
