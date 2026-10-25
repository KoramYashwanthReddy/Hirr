package com.hyrrapp.modules.jobs.form.enums;

/**
 * Safe conditional evaluation operators for conditional form questions.
 * Strictly avoids dynamic script evaluation (zero eval).
 */
public enum ConditionOperator {
    EQUALS,
    NOT_EQUALS,
    CONTAINS,
    NOT_CONTAINS,
    IN,
    NOT_IN,
    GREATER_THAN,
    LESS_THAN,
    IS_EMPTY,
    IS_NOT_EMPTY
}
