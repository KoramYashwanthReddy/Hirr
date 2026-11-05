package com.hyrrapp.search.booleanquery;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Externalized configuration properties and complexity guardrails for HUSP Boolean Search (Module 61).
 */
@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.search.boolean-query")
public class BooleanQueryProperties {

    /**
     * Whether advanced Boolean query parsing is enabled. When false, queries are treated purely as keyword search.
     */
    private boolean enabled = true;

    /**
     * Maximum character length of a Boolean query string before rejection.
     */
    private int maxQueryLength = 200;

    /**
     * Maximum number of lexical tokens permitted in a Boolean expression.
     */
    private int maxTokens = 30;

    /**
     * Maximum AST expression nesting depth permitted (e.g. nested parentheses and binary trees).
     */
    private int maxNestingDepth = 5;

    /**
     * Maximum number of OR clauses permitted to prevent combinatorial blowup in OpenSearch query execution.
     */
    private int maxOrClauses = 10;

    /**
     * Maximum number of NOT negation clauses permitted.
     */
    private int maxNotClauses = 5;

    /**
     * Maximum number of field-specific predicates (e.g. skill:Java) permitted.
     */
    private int maxFieldPredicates = 10;
}

