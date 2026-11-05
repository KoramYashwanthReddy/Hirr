package com.hyrrapp.search.booleanquery;

/**
 * Token types supported by the HUSP Boolean Query Lexer (Module 61).
 */
public enum BooleanTokenType {
    TERM,
    PHRASE,
    AND,
    OR,
    NOT,
    LPAREN,
    RPAREN,
    EOF
}

