package com.hyrrapp.search.booleanquery.ast;

import lombok.Value;

import java.util.Objects;

/**
 * Unary logical NOT negation node (Module 61).
 */
@Value
public class NotNode implements BooleanExpressionNode {

    BooleanExpressionNode expression;

    public NotNode(BooleanExpressionNode expression) {
        this.expression = Objects.requireNonNull(expression, "Negated expression must not be null");
    }

    @Override
    public <T> T accept(BooleanQueryVisitor<T> visitor) {
        return visitor.visit(this);
    }

    @Override
    public int depth() {
        return 1 + expression.depth();
    }

    @Override
    public int nodeCount() {
        return 1 + expression.nodeCount();
    }

    @Override
    public String toCanonicalString() {
        return "NOT " + expression.toCanonicalString();
    }
}

