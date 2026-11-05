package com.hyrrapp.search.booleanquery;

import lombok.Value;

/**
 * Immutable token produced during Boolean query lexical analysis (Module 61).
 */
@Value
public class BooleanQueryToken {

    BooleanTokenType type;
    String value;
    String fieldQualifier; // Optional field prefix such as "skill", "title", "location", or null
    int startOffset;
    int endOffset;

    public boolean isOperator() {
        return type == BooleanTokenType.AND
                || type == BooleanTokenType.OR
                || type == BooleanTokenType.NOT;
    }

    public boolean isOperand() {
        return type == BooleanTokenType.TERM
                || type == BooleanTokenType.PHRASE;
    }

    public boolean isFieldQualified() {
        return fieldQualifier != null && !fieldQualifier.isBlank();
    }
}

