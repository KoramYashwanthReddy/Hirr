package com.hyrrapp.search.document;

import lombok.EqualsAndHashCode;
import lombok.Getter;

import java.io.Serializable;
import java.util.Objects;

/**
 * Deterministic and immutable document identity for HUSP search documents.
 * Format: {entity_type_code}:{source_entity_id} (e.g. "job:101", "candidate:502", "company:42").
 */
@Getter
@EqualsAndHashCode
public final class SearchDocumentId implements Serializable, Comparable<SearchDocumentId> {

    private final SearchEntityType entityType;
    private final Long sourceId;
    private final String value;

    private SearchDocumentId(SearchEntityType entityType, Long sourceId) {
        this.entityType = Objects.requireNonNull(entityType, "SearchEntityType must not be null");
        this.sourceId = Objects.requireNonNull(sourceId, "sourceId must not be null");
        if (sourceId <= 0) {
            throw new IllegalArgumentException("sourceId must be a positive integer, got: " + sourceId);
        }
        this.value = entityType.getCode() + ":" + sourceId;
    }

    public static SearchDocumentId of(SearchEntityType entityType, Long sourceId) {
        return new SearchDocumentId(entityType, sourceId);
    }

    public static SearchDocumentId parse(String idString) {
        if (idString == null || idString.isBlank()) {
            throw new IllegalArgumentException("Document id string must not be null or blank");
        }
        String[] parts = idString.trim().split(":", 2);
        if (parts.length != 2) {
            throw new IllegalArgumentException("Malformed search document id '" + idString + "'. Expected format '{entity_type}:{source_id}'");
        }
        SearchEntityType type = SearchEntityType.fromCode(parts[0]);
        try {
            Long sourceId = Long.parseLong(parts[1]);
            return of(type, sourceId);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid numeric sourceId in document id: '" + parts[1] + "'");
        }
    }

    @Override
    public String toString() {
        return value;
    }

    @Override
    public int compareTo(SearchDocumentId o) {
        if (o == null) return 1;
        return this.value.compareTo(o.value);
    }
}

