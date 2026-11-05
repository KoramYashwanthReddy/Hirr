package com.hyrrapp.search.booleanquery.ast;

import lombok.Value;

import java.util.Objects;

/**
 * Binary logical AND expression node (Module 61).
 */
@Value
public class AndNode implements BooleanExpressionNode {

    BooleanExpressionNode left;
    BooleanExpressionNode right;

    public AndNode(BooleanExpressionNode left, BooleanExpressionNode right) {
        this.left = Objects.requireNonNull(left, "Left child of AND node must not be null");
        this.right = Objects.requireNonNull(right, "Right child of AND node must not be null");
    }

    @Override
    public <T> T accept(BooleanQueryVisitor<T> visitor) {
        return visitor.visit(this);
    }

    @Override
    public int depth() {
        return 1 + Math.max(left.depth(), right.depth());
    }

    @Override
    public int nodeCount() {
        return 1 + left.nodeCount() + right.nodeCount();
    }

    @Override
    public String toCanonicalString() {
        return left.toCanonicalString() + " AND " + right.toCanonicalString();
    }
}

