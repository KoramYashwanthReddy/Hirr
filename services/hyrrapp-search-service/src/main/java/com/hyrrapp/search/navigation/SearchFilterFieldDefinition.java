package com.hyrrapp.search.navigation;

import com.hyrrapp.search.api.SearchFilterOperator;
import com.hyrrapp.search.document.SearchEntityType;
import lombok.Builder;
import lombok.Value;

import java.util.Set;

/**
 * Immutable server-side definition of an approved filter field for HUSP (Module 22).
 */
@Value
@Builder
public class SearchFilterFieldDefinition {

    public enum FilterValueType {
        KEYWORD_ENUM,
        STRING,
        INTEGER,
        LONG_ID,
        BOOLEAN
    }

    /**
     * Public filter field name accepted in {@code UnifiedSearchRequest.filters}.
     */
    String publicField;

    /**
     * Entity types for which this filter field is supported.
     */
    Set<SearchEntityType> applicableEntityTypes;

    /**
     * Verified physical OpenSearch field path.
     */
    String openSearchFieldPath;

    /**
     * Expected value type.
     */
    FilterValueType valueType;

    /**
     * Allowed comparison operators for this field.
     */
    Set<SearchFilterOperator> allowedOperators;

    /**
     * Optional allowlist of canonical uppercase enum values (when valueType == KEYWORD_ENUM).
     */
    @Builder.Default
    Set<String> allowedEnumValues = Set.of();

    /**
     * Whether OpenSearch keyword queries on this field should use lowercased values
     * (matching the custom keyword normalizers in jobs/candidates/companies/documents mappings).
     */
    @Builder.Default
    boolean lowercaseKeywordInOpenSearch = true;

    public boolean supportsEntity(SearchEntityType entityType) {
        return entityType != null && applicableEntityTypes != null && applicableEntityTypes.contains(entityType);
    }

    public boolean supportsOperator(SearchFilterOperator operator) {
        return operator != null && allowedOperators != null && allowedOperators.contains(operator);
    }
}

