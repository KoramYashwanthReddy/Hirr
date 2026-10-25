package com.hyrrapp.common.event.catalog;

import lombok.Value;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Encapsulates validation findings for event envelopes and payload contracts.
 */
@Value
public class ValidationResult {
    boolean valid;
    List<String> errors;
    List<String> warnings;

    public static ValidationResult success() {
        return new ValidationResult(true, Collections.emptyList(), Collections.emptyList());
    }

    public static ValidationResult successWithWarnings(List<String> warnings) {
        return new ValidationResult(true, Collections.emptyList(), Collections.unmodifiableList(warnings));
    }

    public static ValidationResult failure(List<String> errors) {
        return new ValidationResult(false, Collections.unmodifiableList(errors), Collections.emptyList());
    }

    public static ValidationResult failure(String singleError) {
        return new ValidationResult(false, List.of(singleError), Collections.emptyList());
    }
}
