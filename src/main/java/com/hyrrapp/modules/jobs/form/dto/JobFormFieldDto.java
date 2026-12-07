package com.hyrrapp.modules.jobs.form.dto;

import com.hyrrapp.modules.jobs.form.enums.JobFormFieldType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Representation of a single dynamic form question or field.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobFormFieldDto {

    /**
     * Stable, immutable field identifier within a schema version (e.g. "work_auth", "years_experience").
     * Renaming the display label does NOT alter the fieldKey.
     */
    private String fieldKey;

    /**
     * User-facing label displayed to candidates.
     */
    private String label;

    /**
     * Input data type and UI widget type.
     */
    private JobFormFieldType fieldType;

    /**
     * Whether candidates are required to answer this field (if visible).
     */
    @Builder.Default
    private boolean required = false;

    /**
     * Explanatory text rendered below the input.
     */
    private String helpText;

    /**
     * Placeholder hint rendered inside the input.
     */
    private String placeholder;

    /**
     * Sort order index when rendering form questions.
     */
    @Builder.Default
    private int displayOrder = 0;

    /**
     * Permitted options for choice and dropdown fields.
     */
    private List<String> options;

    /**
     * Optional validation rules (min/max length, regex, range).
     */
    private FieldValidationRules validationRules;

    /**
     * Optional conditional visibility rule based on another question.
     */
    private FieldConditionalRule conditionalRule;

    /**
     * Expected / ideal answer used by recruiters for screening and filtering applicants.
     */
    private String expectedAnswer;

    /**
     * Whether mismatching the expected answer flags the application as a screening dealbreaker.
     */
    @Builder.Default
    private boolean dealbreaker = false;
}
