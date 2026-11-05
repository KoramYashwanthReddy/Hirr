package com.hyrrapp.search.ranking.config;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Thrown when an administrative ranking configuration update or feature flag toggle fails validation.
 */
@ResponseStatus(HttpStatus.BAD_REQUEST)
public class RankingConfigurationValidationException extends RuntimeException {

    public RankingConfigurationValidationException(String message) {
        super(message);
    }

    public RankingConfigurationValidationException(String message, Throwable cause) {
        super(message, cause);
    }
}

