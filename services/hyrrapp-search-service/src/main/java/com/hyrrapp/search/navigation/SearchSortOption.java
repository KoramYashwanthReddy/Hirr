package com.hyrrapp.search.navigation;

import com.hyrrapp.search.document.SearchEntityType;
import lombok.Builder;
import lombok.Value;

import java.util.Set;

/**
 * Immutable definition of an approved, server-controlled sort option for HUSP (Module 22).
 */
@Value
@Builder
public class SearchSortOption {

    /**
     * Canonical public sort key returned in responses (e.g. "relevance", "date_desc", "salary_desc").
     */
    String canonicalKey;

    /**
     * Accepted request aliases (all lowercased, e.g. "recent", "createdat", "salary_high").
     */
    Set<String> acceptedAliases;

    /**
     * Entity types for which this sort option is valid and mapped.
     */
    Set<SearchEntityType> applicableEntityTypes;

    /**
     * Physical OpenSearch field path (or "_score" for relevance).
     */
    String openSearchFieldPath;

    /**
     * Primary sort direction ("ASC" or "DESC").
     */
    String direction;

    /**
     * Missing value placement policy ("_last" or "_first").
     */
    @Builder.Default
    String missingPolicy = "_last";

    /**
     * Deterministic tie-breaker OpenSearch field path (always "id").
     */
    @Builder.Default
    String tieBreakerField = "id";

    /**
     * Deterministic tie-breaker direction (always "ASC").
     */
    @Builder.Default
    String tieBreakerDirection = "ASC";

    public boolean supportsEntity(SearchEntityType entityType) {
        return entityType != null && applicableEntityTypes != null && applicableEntityTypes.contains(entityType);
    }

    public boolean isRelevanceSort() {
        return "_score".equals(openSearchFieldPath);
    }
}

