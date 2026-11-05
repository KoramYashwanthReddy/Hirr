package com.hyrrapp.search.normalization;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/**
 * Validated configuration properties for HUSP Search Query Normalization (Module 19).
 */
@Data
@Validated
@Component
@ConfigurationProperties(prefix = "hyrrapp.search.normalization")
public class SearchQueryNormalizationProperties {

    /**
     * Master toggle for the structured query normalizer pipeline. Defaults to true.
     */
    private boolean enabled = true;

    /**
     * Maximum permitted length of a normalized search query in Unicode characters (aligned with Module 18).
     */
    @Min(10)
    @Max(500)
    private int maxQueryLength = 200;

    /**
     * Hard pre-processing scan ceiling in UTF-16 code units to prevent resource exhaustion
     * on pathological inputs before Unicode normalization.
     */
    @Min(200)
    @Max(2000)
    private int maxInputScanLength = 1000;

    /**
     * Maximum number of lexical tokens permitted in a single search query.
     */
    @Min(1)
    @Max(64)
    private int maxTokenCount = 32;

    /**
     * Maximum consecutive identical decorative punctuation characters retained in display text.
     */
    @Min(1)
    @Max(5)
    private int maxRepeatedPunctuation = 1;
}

