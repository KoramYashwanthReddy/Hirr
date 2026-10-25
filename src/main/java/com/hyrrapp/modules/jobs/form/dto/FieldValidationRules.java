package com.hyrrapp.modules.jobs.form.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Validation rules supported on dynamic form fields.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FieldValidationRules {
    private Integer minLength;
    private Integer maxLength;
    private Double minValue;
    private Double maxValue;
    private String regexPattern;
    private Integer maxFileSizeMb;
    private List<String> allowedExtensions;
}
