package com.hyrrapp.search.booleanquery;

import com.hyrrapp.search.api.SearchRequestValidationException;

/**
 * Exception thrown when a Boolean search query fails syntax, parsing, operator, or complexity validation (Module 61).
 */
public class BooleanQueryValidationException extends SearchRequestValidationException {

    public BooleanQueryValidationException(String errorMessage) {
        super("query", errorMessage);
    }

    public BooleanQueryValidationException(String field, String errorMessage) {
        super(field, errorMessage);
    }
}

