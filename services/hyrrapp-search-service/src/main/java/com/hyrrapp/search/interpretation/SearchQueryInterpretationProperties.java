package com.hyrrapp.search.interpretation;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/**
 * Validated configuration properties for HUSP Query Interpretation, Synonyms, and Typographical Recovery (Module 21).
 */
@Data
@Validated
@Component
@ConfigurationProperties(prefix = "hyrrapp.search.interpretation")
public class SearchQueryInterpretationProperties {

    /**
     * Master toggle for the query interpretation layer. Defaults to true.
     */
    private boolean enabled = true;

    /**
     * Whether governed synonym expansion is enabled. Defaults to true.
     */
    private boolean synonymsEnabled = true;

    /**
     * Whether controlled typographical recovery is enabled. Defaults to true.
     */
    private boolean typoRecoveryEnabled = true;

    /**
     * Maximum number of synonym query alternatives generated per search request.
     */
    @Min(1)
    @Max(10)
    private int maxSynonymAlternatives = 4;

    /**
     * Maximum number of typographical recovery candidates generated per search request.
     */
    @Min(1)
    @Max(5)
    private int maxTypoCandidates = 2;

    /**
     * Minimum character length for a token to be eligible for typographical recovery.
     * Protects short terms like 'c', 'go', 'sql', 'java', 'hr', 'ui', 'qa'.
     */
    @Min(4)
    @Max(10)
    private int minTypoTokenLength = 5;

    /**
     * Maximum Damerau-Levenshtein edit distance allowed for long tokens (length >= 8).
     */
    @Min(1)
    @Max(2)
    private int maxEditDistance = 2;
}

