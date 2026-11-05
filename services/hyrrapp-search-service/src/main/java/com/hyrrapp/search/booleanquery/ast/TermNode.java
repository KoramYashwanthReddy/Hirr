package com.hyrrapp.search.booleanquery.ast;

import lombok.Value;

/**
 * Leaf node representing a single search term, optionally qualified by an indexed field name (Module 61).
 */
@Value
public class TermNode implements BooleanExpressionNode {

    String term;
    String fieldQualifier; // Nullable; e.g. "skill", "title", "location"

    public TermNode(String term) {
        this(term, null);
    }

    public TermNode(String term, String fieldQualifier) {
        if (term == null || term.isBlank()) {
            throw new IllegalArgumentException("Term value must not be blank");
        }
        this.term = term.trim();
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
        if (fieldQualifier != null) {
            return fieldQualifier + ":" + term;
        }
        return term;
    }
}

