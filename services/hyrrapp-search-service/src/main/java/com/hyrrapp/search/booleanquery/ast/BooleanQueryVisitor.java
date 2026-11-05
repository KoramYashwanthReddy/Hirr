package com.hyrrapp.search.booleanquery.ast;

/**
 * Visitor interface for traversing the Boolean Query AST (Module 61).
 *
 * @param <T> Return type of the visitor operations
 */
public interface BooleanQueryVisitor<T> {

    T visit(TermNode node);

    T visit(PhraseNode node);

    T visit(AndNode node);

    T visit(OrNode node);

    T visit(NotNode node);

    T visit(GroupNode node);
}

