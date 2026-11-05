package com.hyrrapp.search.booleanquery.ast;

import lombok.Value;

import java.util.Objects;

/**
 * Parenthesized grouping expression node: (inner) (Module 61).
 */
@Value
public class GroupNode implements BooleanExpressionNode {

    BooleanExpressionNode inner;

    public GroupNode(BooleanExpressionNode inner) {
        this.inner = Objects.requireNonNull(inner, "Grouped inner expression must not be null");
    }

    @Override
    public <T> T accept(BooleanQueryVisitor<T> visitor) {
        return visitor.visit(this);
    }

    @Override
    public int depth() {
        return 1 + inner.depth();
    }

    @Override
    public int nodeCount() {
        return 1 + inner.nodeCount();
    }

    @Override
    public String toCanonicalString() {
        return "(" + inner.toCanonicalString() + ")";
    }
}

