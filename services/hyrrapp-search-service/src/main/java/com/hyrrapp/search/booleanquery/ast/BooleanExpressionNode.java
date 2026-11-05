package com.hyrrapp.search.booleanquery.ast;

/**
 * Base interface for all Abstract Syntax Tree (AST) nodes representing Boolean search expressions (Module 61).
 */
public interface BooleanExpressionNode {

    <T> T accept(BooleanQueryVisitor<T> visitor);

    /**
     * Maximum depth of the expression tree from this node.
     */
    int depth();

    /**
     * Total number of AST nodes rooted at this node.
     */
    int nodeCount();

    /**
     * Canonical string representation of the Boolean expression.
     */
    String toCanonicalString();
}

