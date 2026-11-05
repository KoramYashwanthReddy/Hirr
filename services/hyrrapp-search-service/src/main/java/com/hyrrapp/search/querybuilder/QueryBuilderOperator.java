package com.hyrrapp.search.querybuilder;

import java.util.EnumSet;
import java.util.Set;

public enum QueryBuilderOperator {
    // Text Operators
    CONTAINS("contains", EnumSet.of(QueryBuilderFieldType.TEXT, QueryBuilderFieldType.MULTI_VALUE, QueryBuilderFieldType.LOCATION)),
    EQUALS("=", EnumSet.of(QueryBuilderFieldType.TEXT, QueryBuilderFieldType.NUMBER, QueryBuilderFieldType.DATE, QueryBuilderFieldType.LOCATION, QueryBuilderFieldType.MULTI_VALUE)),
    DOES_NOT_CONTAIN("does not contain", EnumSet.of(QueryBuilderFieldType.TEXT, QueryBuilderFieldType.MULTI_VALUE)),
    STARTS_WITH("starts with", EnumSet.of(QueryBuilderFieldType.TEXT)),
    EXACT_PHRASE("exact phrase", EnumSet.of(QueryBuilderFieldType.TEXT)),

    // Number / Range Operators
    GREATER_THAN(">", EnumSet.of(QueryBuilderFieldType.NUMBER, QueryBuilderFieldType.DATE, QueryBuilderFieldType.RANGE)),
    LESS_THAN("<", EnumSet.of(QueryBuilderFieldType.NUMBER, QueryBuilderFieldType.DATE, QueryBuilderFieldType.RANGE)),
    GREATER_THAN_OR_EQUAL(">=", EnumSet.of(QueryBuilderFieldType.NUMBER, QueryBuilderFieldType.DATE, QueryBuilderFieldType.RANGE)),
    LESS_THAN_OR_EQUAL("<=", EnumSet.of(QueryBuilderFieldType.NUMBER, QueryBuilderFieldType.DATE, QueryBuilderFieldType.RANGE)),
    BETWEEN("between", EnumSet.of(QueryBuilderFieldType.NUMBER, QueryBuilderFieldType.DATE, QueryBuilderFieldType.RANGE)),
    MINIMUM("min", EnumSet.of(QueryBuilderFieldType.NUMBER, QueryBuilderFieldType.RANGE)),
    MAXIMUM("max", EnumSet.of(QueryBuilderFieldType.NUMBER, QueryBuilderFieldType.RANGE)),

    // Date Specific
    BEFORE("before", EnumSet.of(QueryBuilderFieldType.DATE)),
    AFTER("after", EnumSet.of(QueryBuilderFieldType.DATE)),
    ON("on", EnumSet.of(QueryBuilderFieldType.DATE)),

    // Boolean Specific
    IS_TRUE("is true", EnumSet.of(QueryBuilderFieldType.BOOLEAN)),
    IS_FALSE("is false", EnumSet.of(QueryBuilderFieldType.BOOLEAN)),

    // Multi-Value Specific
    CONTAINS_ANY("contains any", EnumSet.of(QueryBuilderFieldType.MULTI_VALUE, QueryBuilderFieldType.TEXT)),
    CONTAINS_ALL("contains all", EnumSet.of(QueryBuilderFieldType.MULTI_VALUE, QueryBuilderFieldType.TEXT)),
    EXCLUDES("excludes", EnumSet.of(QueryBuilderFieldType.MULTI_VALUE, QueryBuilderFieldType.TEXT)),

    // Location Specific
    WITHIN("within", EnumSet.of(QueryBuilderFieldType.LOCATION));

    private final String symbol;
    private final Set<QueryBuilderFieldType> supportedTypes;

    QueryBuilderOperator(String symbol, Set<QueryBuilderFieldType> supportedTypes) {
        this.symbol = symbol;
        this.supportedTypes = supportedTypes;
    }

    public String getSymbol() {
        return symbol;
    }

    public boolean supports(QueryBuilderFieldType type) {
        return supportedTypes.contains(type);
    }

    public boolean requiresSecondaryValue() {
        return this == BETWEEN;
    }

    public boolean requiresNoValue() {
        return this == IS_TRUE || this == IS_FALSE;
    }
}
