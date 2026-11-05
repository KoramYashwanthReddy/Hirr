package com.hyrrapp.modules.automation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Granular detail for individual condition evaluation in a dry run or execution attempt (Module 33).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConditionEvaluationDetailDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private String field;
    private String operator;
    private String expectedValue;
    private String actualValue;
    private boolean matched;
    private String reason;
}

