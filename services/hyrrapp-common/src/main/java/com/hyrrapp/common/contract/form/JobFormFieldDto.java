package com.hyrrapp.common.contract.form;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Representation of a single dynamic form field or question within a published version.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobFormFieldDto {

    /**
     * Stable, immutable field identifier within a schema version (e.g. "years_experience").
     */
    private String fieldKey;

    /**
     * User-facing label rendered on form.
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
     * Placeholder text rendered inside the input.
     */
    private String placeholder;

    /**
     * Display sort order index.
     */
    @Builder.Default
    private int displayOrder = 0;

    /**
     * Permitted options for dropdown or multi-select fields.
     */
    @Builder.Default
    private List<String> options = new ArrayList<>();

    /**
     * Validation rules applicable to this field.
     */
    private FieldValidationRules validationRules;

    /**
     * Optional conditional display rule.
     */
    private FieldConditionalRule conditionalRule;
}
