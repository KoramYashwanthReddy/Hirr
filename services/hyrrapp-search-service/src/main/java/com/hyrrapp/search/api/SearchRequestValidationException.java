package com.hyrrapp.search.api;

import lombok.Getter;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Exception raised when a UnifiedSearchRequest fails server-side contract or allowlist validation.
 */
@Getter
public class SearchRequestValidationException extends RuntimeException {

    private final Map<String, String> fieldErrors;

    public SearchRequestValidationException(String message, Map<String, String> fieldErrors) {
        super(message);
        this.fieldErrors = fieldErrors != null
                ? Collections.unmodifiableMap(new LinkedHashMap<>(fieldErrors))
                : Collections.emptyMap();
    }

    public SearchRequestValidationException(String field, String errorMessage) {
        super("Validation failed: " + field + ": " + errorMessage);
        Map<String, String> map = new LinkedHashMap<>();
        map.put(field, errorMessage);
        this.fieldErrors = Collections.unmodifiableMap(map);
    }
}

