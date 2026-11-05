package com.hyrrapp.search.governance.config;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Validation outcome evaluated prior to activating any search configuration mutation (Module 57).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchConfigValidationResult {

    private boolean valid;
    private List<String> validationErrors;
    private List<String> warnings;
    private String validatedBy;

    public static SearchConfigValidationResult success(String validator) {
        return SearchConfigValidationResult.builder()
                .valid(true)
                .validationErrors(List.of())
                .warnings(List.of())
                .validatedBy(validator)
                .build();
    }

    public static SearchConfigValidationResult failure(List<String> errors, String validator) {
        return SearchConfigValidationResult.builder()
                .valid(false)
                .validationErrors(errors)
                .warnings(List.of())
                .validatedBy(validator)
                .build();
    }
}

