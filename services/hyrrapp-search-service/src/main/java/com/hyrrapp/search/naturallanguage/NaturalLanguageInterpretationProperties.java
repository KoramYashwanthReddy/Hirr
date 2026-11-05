package com.hyrrapp.search.naturallanguage;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Configuration properties for deterministic natural language search query parsing (Module 62).
 */
@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.search.natural-language")
public class NaturalLanguageInterpretationProperties {

    /**
     * Whether natural language query interpretation is globally enabled.
     */
    private boolean enabled = true;

    /**
     * Maximum allowed characters for natural language query input.
     */
    private int maxQueryLength = 200;

    /**
     * Maximum words / tokens evaluated in sentence parser.
     */
    private int maxTokens = 30;

    /**
     * Minimum words required in query to trigger natural language sentence detection.
     */
    private int minSentenceWordCount = 2;
}

