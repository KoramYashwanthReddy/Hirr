package com.hyrrapp.search.api;

/**
 * Exception raised when the search execution engine is unavailable or retrieval for a requested
 * domain has not yet been enabled (preventing fabricated or misleading search results).
 */
public class SearchExecutionUnavailableException extends RuntimeException {

    public SearchExecutionUnavailableException(String message) {
        super(message);
    }

    public SearchExecutionUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}

