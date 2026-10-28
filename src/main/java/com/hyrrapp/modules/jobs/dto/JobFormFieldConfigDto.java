package com.hyrrapp.modules.jobs.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * Metadata configuration for an individual field within the dynamic job creation form engine.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobFormFieldConfigDto {

    private String fieldKey;

    private String label;

    private String fieldType; // TEXT, TEXTAREA, SELECT, NUMBER, CHECKBOX, RADIO, DATE, EMAIL

    @Builder.Default
    private boolean required = false;

    private String placeholder;

    private String helpText;

    private Object defaultValue;

    private Integer displayOrder;

    private List<String> options;

    private Map<String, Object> validationRules; // minLength, maxLength, minValue, maxValue, pattern

    private Map<String, Object> conditionalRule; // dependsOnFieldKey, operator, expectedValue
}
