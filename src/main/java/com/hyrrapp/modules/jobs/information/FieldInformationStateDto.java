package com.hyrrapp.modules.jobs.information;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Standardized field-level quality & state projection for Module 19.
 * Reflects whether a field is provided, missing, undisclosed, verified, or in conflict.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class FieldInformationStateDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private String fieldName;
    private InformationState state;
    private String displayValue;
    private Boolean isVerified;
    private Boolean isConflicting;
    private String conflictReason;
    private String candidateGuidance;
}

