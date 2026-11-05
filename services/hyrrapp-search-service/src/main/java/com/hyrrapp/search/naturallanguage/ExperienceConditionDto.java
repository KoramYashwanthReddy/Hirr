package com.hyrrapp.search.naturallanguage;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Structured representation of an extracted experience condition (Module 62).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExperienceConditionDto {
    private ExperienceOperator operator;
    private Integer minYears;
    private Integer maxYears;
    private String displayPhrase;
}

