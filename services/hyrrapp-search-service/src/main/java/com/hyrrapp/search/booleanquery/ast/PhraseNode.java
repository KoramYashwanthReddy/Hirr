package com.hyrrapp.search.booleanquery.ast;

import lombok.Value;

/**
 * Leaf node representing an exact quoted phrase, optionally qualified by an indexed field name (Module 61).
 */
@Value
public class PhraseNode implements BooleanExpressionNode {

    String phrase;
    String fieldQualifier; // Nullable; e.g. "title", "skill"

    public PhraseNode(String phrase) {
        this(phrase, null);
    }

    public PhraseNode(String phrase, String fieldQualifier) {
        if (phrase == null || phrase.isBlank()) {
            throw new IllegalArgumentException("Phrase value must not be blank");
        }
        this.phrase = phrase.trim();
        this.fieldQualifier = (fieldQualifier != null && !fieldQualifier.isBlank())
                ? fieldQualifier.trim().toLowerCase(java.util.Locale.ROOT)
                : null;
    }

    @Override
    public <T> T accept(BooleanQueryVisitor<T> visitor) {
        return visitor.visit(this);
    }

    @Override
    public int depth() {
        return 1;
    }

    @Override
    public int nodeCount() {
        return 1;
    }

    @Override
    public String toCanonicalString() {
        String quoted = "\"" + phrase.replace("\"", "\\\"") + "\"";
        if (fieldQualifier != null) {
            return fieldQualifier + ":" + quoted;
        }
        return quoted;
    }
}

